<template>
  <!-- 财务页：二级复核 + 登记实际花费结算 -->
  <div class="role-page">
    <header class="role-header">
      <div>
        <h1 class="role-title">财务（二级审批 / 结算）</h1>
        <p class="role-sub">大额申请需先二级确认，再登记实际花费结清冻结</p>
      </div>
      <button class="btn btn-ghost" type="button" @click="goLogin">切换操作人</button>
    </header>

    <section class="cards">
      <div class="card">
        <p class="card-label">待二级确认</p>
        <p class="card-value">{{ pendingL2.length }}</p>
      </div>
      <div class="card">
        <p class="card-label">待结算</p>
        <p class="card-value">{{ items.length }}</p>
      </div>
      <div class="card">
        <p class="card-label">已结算合计</p>
        <p class="card-value">¥ {{ money(settledTotal) }}</p>
      </div>
    </section>

    <section>
      <h2 class="section-title">待二级确认（一级已批准，经费不再变动）</h2>
      <table class="table">
        <thead>
          <tr><th>申请人</th><th>申请内容</th><th>项目</th><th>批准金额</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in pendingL2" :key="item.id">
            <td>{{ item.applicant }}</td>
            <td>{{ item.title }}</td>
            <td>{{ projectName(item.project_id) }}</td>
            <td>¥ {{ money(item.approved) }}</td>
            <td>
              <div class="row-actions">
                <button class="btn btn-sm" type="button" @click="l2Approve(item)">二级确认</button>
                <button class="btn btn-sm btn-danger" type="button" @click="l2Reject(item)">二级拒绝</button>
              </div>
            </td>
          </tr>
          <tr v-if="!pendingL2.length">
            <td colspan="5" style="color: var(--text-muted)">暂无待二级确认的申请。</td>
          </tr>
        </tbody>
      </table>
    </section>

    <section style="margin-top: 28px">
      <h2 class="section-title">待结算申请</h2>
      <table class="table">
        <thead>
          <tr><th>申请人</th><th>申请内容</th><th>项目</th><th>批准金额</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in items" :key="item.id">
            <td>{{ item.applicant }}</td>
            <td>{{ item.title }}</td>
            <td>{{ projectName(item.project_id) }}</td>
            <td>¥ {{ money(item.approved) }}</td>
            <td>
              <button class="btn btn-sm" type="button" @click="settle(item)">登记结算</button>
            </td>
          </tr>
          <tr v-if="!items.length">
            <td colspan="5" style="color: var(--text-muted)">暂无待结算申请。</td>
          </tr>
        </tbody>
      </table>
    </section>

    <section style="margin-top: 28px">
      <h2 class="section-title">已结算申请</h2>
      <table class="table">
        <thead>
          <tr><th>申请人</th><th>申请内容</th><th>项目</th><th>申请金额</th><th>批准金额</th><th>实际花费</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in settled" :key="item.id">
            <td>{{ item.applicant }}</td>
            <td>{{ item.title }}</td>
            <td>{{ projectName(item.project_id) }}</td>
            <td>¥ {{ money(item.amount) }}</td>
            <td>¥ {{ money(item.approved) }}</td>
            <td>¥ {{ money(item.actual) }}</td>
          </tr>
          <tr v-if="!settled.length">
            <td colspan="6" style="color: var(--text-muted)">暂无已结算申请</td>
          </tr>
        </tbody>
      </table>
    </section>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { ref, computed, onMounted } from 'vue'
import request from '../api/request'
import { clearToken, operatorId } from '../auth'
import { toApp, toProject, money } from '../api/adapt'

const router = useRouter()
const all = ref([])
const projects = ref([])

const pendingL2 = computed(() => all.value.filter(a => a.status === 'PENDING_L2'))
const items = computed(() => all.value.filter(a => a.status === 'APPROVED'))
const settled = computed(() => all.value.filter(a => a.status === 'SETTLED'))
const settledTotal = computed(() =>
  settled.value.reduce((sum, item) => sum + (item.actual || 0), 0)
)

async function loadData() {
  const [pRes, aRes, mRes] = await Promise.all([
    request.get('/projects'),
    request.get('/applications'),
    request.get('/members')
  ])
  projects.value = pRes.data.map(toProject)
  all.value = aRes.data.map(a => toApp(a, mRes.data))
}

onMounted(async () => {
  try { await loadData() }
  catch (e) { alert('加载失败，请确认后端已启动：' + e.message) }
})

function goLogin() {
  clearToken()
  router.push('/login')
}

function projectName(id) {
  return projects.value.find(p => p.id === id)?.name ?? '未知项目'
}

async function l2Approve(item) {
  try {
    const resp = await request.post(
      '/applications/' + item.applicationId + '/l2approve', null,
      { params: { operatorId: operatorId() } }
    )
    alert(resp.data?.message || '二级确认成功')
    await loadData()
  } catch (e) { alert(e.message || '二级确认失败') }
}

async function l2Reject(item) {
  const reason = prompt('二级拒绝原因：')
  if (reason === null) return
  if (!reason.trim()) return alert('请填写拒绝原因')
  try {
    await request.post(
      '/applications/' + item.applicationId + '/l2reject', null,
      { params: { reason: reason.trim(), operatorId: operatorId() } }
    )
    await loadData()
  } catch (e) { alert(e.message || '二级拒绝失败') }
}

async function settle(item) {
  const max = item.approved
  const input = prompt('实际花费（元），0 ~ ' + max, max)
  if (input === null) return
  const amount = Number(input)
  if (!Number.isFinite(amount) || amount < 0 || amount > max) {
    return alert('实际花费必须在 0 到 ' + max + ' 之间')
  }
  try {
    const resp = await request.post(
      '/applications/' + item.applicationId + '/settle', null,
      { params: { amount: amount, operatorId: operatorId() } }
    )
    alert(resp.data?.message || '结算成功')
    await loadData()
  } catch (e) { alert(e.message || '结算失败') }
}
</script>

<template>
  <!-- 老师页：一级审批，可全额批准 / 减额 / 拒绝 -->
  <div class="role-page">
    <header class="role-header">
      <div>
        <h1 class="role-title">项目老师（一级审批）</h1>
        <p class="role-sub">只能审批指定给自己的申请；批准金额不能超过申请金额</p>
      </div>
      <button class="btn btn-ghost" type="button" @click="goLogin">切换操作人</button>
    </header>

    <section class="cards">
      <div class="card">
        <p class="card-label">待一级审批</p>
        <p class="card-value">{{ items.length }}</p>
      </div>
      <div class="card">
        <p class="card-label">当前操作人</p>
        <p class="card-value" style="font-size:18px">{{ me?.name || '未选择' }}</p>
      </div>
    </section>

    <section>
      <h2 class="section-title">待审批申请</h2>
      <table class="table">
        <thead>
          <tr>
            <th>申请人</th>
            <th>申请内容</th>
            <th>项目</th>
            <th>申请金额</th>
            <th>路径</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in items" :key="item.id">
            <td>{{ item.applicant }}</td>
            <td>{{ item.title }}</td>
            <td>{{ projectName(item.project_id) }}</td>
            <td>¥ {{ money(item.amount) }}</td>
            <td>{{ item.approvalRoute === 'TWO_LEVEL' ? '两级' : '一级' }}</td>
            <td>
              <div class="row-actions">
                <button class="btn btn-sm" type="button" @click="approve(item, item.amount)">全额批准</button>
                <button class="btn btn-sm btn-ghost" type="button" @click="approveReduce(item)">减额批准</button>
                <button class="btn btn-sm btn-danger" type="button" @click="reject(item)">拒绝</button>
              </div>
            </td>
          </tr>
          <tr v-if="!items.length">
            <td colspan="6" style="color: var(--text-muted)">暂无待一级审批的申请。</td>
          </tr>
        </tbody>
      </table>
    </section>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import request from '../api/request'
import { ref, onMounted } from 'vue'
import { clearToken, currentMember, operatorId } from '../auth'
import { toApp, toProject, money } from '../api/adapt'

const router = useRouter()
const items = ref([])
const projects = ref([])
const me = currentMember()

onMounted(async () => {
  try { await loadData() }
  catch (e) { alert('加载失败，请确认后端已启动：' + e.message) }
})

async function loadData() {
  const [pRes, aRes, mRes] = await Promise.all([
    request.get('/projects'),
    request.get('/applications'),
    request.get('/members')
  ])
  projects.value = pRes.data.map(toProject)
  // 后端只按 projectId 过滤，状态在前端筛
  items.value = aRes.data
    .map(a => toApp(a, mRes.data))
    .filter(a => a.status === 'PENDING_L1')
}

function goLogin() {
  clearToken()
  router.push('/login')
}

function projectName(id) {
  return projects.value.find(p => p.id === id)?.name ?? '未知项目'
}

async function approve(item, amount) {
  try {
    const resp = await request.post(
      '/applications/' + item.applicationId + '/approve', null,
      { params: { amount: amount, operatorId: operatorId() } }
    )
    alert(resp.data?.message || '批准成功')
    await loadData()
  } catch (e) {
    alert(e.message || '批准失败')
  }
}

// 减额：弹窗输入批准金额，不能超过原申请金额（后端还会再校验一次）
function approveReduce(item) {
  const input = prompt('批准金额（元），不超过 ' + item.amount, item.amount)
  if (input === null) return
  const amount = Number(input)
  if (!Number.isFinite(amount) || amount <= 0) return alert('金额必须大于 0')
  if (amount > item.amount) return alert('批准金额不能超过申请金额')
  approve(item, amount)
}

async function reject(item) {
  const reason = prompt('拒绝原因：')
  if (reason === null) return
  if (!reason.trim()) return alert('请填写拒绝原因')
  try {
    await request.post(
      '/applications/' + item.applicationId + '/reject', null,
      { params: { reason: reason.trim(), operatorId: operatorId() } }
    )
    await loadData()
  } catch (e) {
    alert(e.message || '拒绝失败')
  }
}
</script>

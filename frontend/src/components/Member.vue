<template>
  <!-- 成员页：查看项目经费，提交并跟踪自己的申请 -->
  <div class="role-page">
    <header class="role-header">
      <div>
        <h1 class="role-title">项目成员</h1>
        <p class="role-sub">查看项目经费</p>
      </div>
      <button class="btn btn-ghost" type="button" @click="goLogin">切换操作人</button>
    </header>

    <!-- 经费卡片：GET /api/projects 一次就把三个罐子都返回了 -->
    <section class="cards">
      <div class="card" v-for="p in projects" :key="p.id">
        <p class="card-label">{{ p.name }}</p>
        <template v-if="summaries[p.id]">
          <p class="card-value">¥ {{ money(summaries[p.id].available) }}</p>
          <p class="card-hint">可用</p>
          <dl class="card-rows">
            <div><dt>总预算</dt><dd>¥ {{ money(summaries[p.id].budget) }}</dd></div>
            <div><dt>冻结</dt><dd>¥ {{ money(summaries[p.id].frozen) }}</dd></div>
            <div><dt>已使用</dt><dd>¥ {{ money(summaries[p.id].used) }}</dd></div>
          </dl>
        </template>
        <p v-else class="card-hint">经费加载中…</p>
      </div>
      <p v-if="!projects.length" class="card-hint">库里还没有项目，提交申请时勾选「自动新建项目」即可。</p>
    </section>

    <!-- 申请列表 -->
    <section>
      <div class="section-head">
        <h2 class="section-title">我的申请（当前操作人：{{ me?.name || '未选择' }}）</h2>
        <button id="application" type="button" @click="openForm">我需要money</button>
      </div>
      <table class="table">
        <thead>
          <tr>
            <th>申请内容</th>
            <th>项目</th>
            <th>申请金额</th>
            <th>批准金额</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in applications" :key="item.id">
            <td>{{ item.title }}</td>
            <td>{{ projectName(item.project_id) }}</td>
            <td>¥ {{ money(item.amount) }}</td>
            <td>{{ item.approved === null ? '—' : '¥ ' + money(item.approved) }}</td>
            <td><span class="tag" :class="tagOf(item.status).cls">{{ tagOf(item.status).text }}</span></td>
            <td>
              <div class="row-actions">
                <button class="btn btn-sm" type="button" @click="openDetail(item)">查看</button>
                <button
                  v-if="item.status === 'PENDING_L1' || item.status === 'PENDING_L2'"
                  class="btn btn-sm btn-ghost"
                  type="button"
                  @click="cancelApplication(item.id)"
                >取消</button>
              </div>
            </td>
          </tr>
          <tr v-if="!applications.length">
            <td colspan="6" style="color: var(--text-muted)">无申请单，点上方「我需要money」新建一张。</td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 新建申请弹窗 -->
    <div class="modal-mask" v-if="showForm">
      <div class="modal">
        <h2 class="section-title">新建申请（提交冻结金额）</h2>

        <label class="field">
          项目来源
          <select v-model="form.useNewProject">
            <option :value="false">用下面选中的项目</option>
            <option :value="true">自动新建一个项目（编号由数据库分配）</option>
          </select>
        </label>

        <template v-if="!form.useNewProject">
          <label class="field">
            项目
            <select v-model.number="form.projectId">
              <option v-for="p in projects" :key="p.id" :value="p.id">
                #{{ p.id }} {{ p.name }}（可用 ¥{{ money(p.available) }}）
              </option>
            </select>
          </label>
        </template>
        <template v-else>
          <label class="field">
            新项目名称
            <input v-model="form.projectName" type="text" placeholder="例如：实验材料采购">
          </label>
          <label class="field">
            新项目总预算（元）
            <input v-model.number="form.projectTotal" type="number" min="1">
          </label>
        </template>

        <label class="field">
          申请用途
          <input v-model="form.purpose" type="text" placeholder="例如：实验用内存条">
        </label>

        <label class="field">
          申请金额（元，整数）
          <input v-model.number="form.amount" type="number" min="1">
        </label>

        <div class="modal-actions">
          <button class="btn btn-ghost" type="button" @click="showForm = false">取消</button>
          <button class="btn" type="button" @click="submitForm">提交申请（冻结）</button>
        </div>
      </div>
    </div>
  </div>

  <!-- 查看详情弹窗 -->
  <div class="modal-mask" v-if="selected">
    <div class="modal">
      <h2 class="section-title">申请详情</h2>
      <dl class="detail">
        <dt>申请内容</dt><dd>{{ selected.title }}</dd>
        <dt>项目</dt><dd>{{ projectName(selected.project_id) }}</dd>
        <dt>申请金额</dt><dd>¥ {{ money(selected.amount) }}</dd>
        <dt>批准金额</dt><dd>{{ selected.approved === null ? '—' : '¥ ' + money(selected.approved) }}</dd>
        <dt>实际花费</dt><dd>{{ selected.actual === null ? '尚未结算' : '¥ ' + money(selected.actual) }}</dd>
        <dt>审批路径</dt><dd>{{ selected.approvalRoute === 'TWO_LEVEL' ? '两级审批' : '一级审批' }}</dd>
        <dt>状态</dt><dd>{{ tagOf(selected.status).text }}</dd>
        <dt>备注</dt><dd>{{ selected.reason || '—' }}</dd>
      </dl>
      <div class="modal-actions">
        <button class="btn" type="button" @click="selected = null">关闭</button>
      </div>
    </div>
  </div>

</template>

<script setup>
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import request from '../api/request'
import { clearToken, currentMember, operatorId } from '../auth'
import { toApp, toProject, toSummary, money } from '../api/adapt'

const router = useRouter()

const projects = ref([])
const applications = ref([])
const summaries = ref({})
const showForm = ref(false)
const selected = ref(null)
const me = currentMember()
const form = ref({
  useNewProject: false,
  projectId: null,
  projectName: '新项目',
  projectTotal: 1000,
  purpose: '',
  amount: null
})

const statusMap = {
  DRAFT:      { text: '草稿',       cls: 'tag-done' },
  PENDING_L1: { text: '待一级审批', cls: 'tag-pending' },
  PENDING_L2: { text: '待二级审批', cls: 'tag-pending' },
  APPROVED:   { text: '已批准',     cls: 'tag-approved' },
  REJECTED:   { text: '已拒绝',     cls: 'tag-done' },
  CANCELED:   { text: '已取消',     cls: 'tag-done' },
  SETTLED:    { text: '已结算',     cls: 'tag-done' }
}
const tagOf = s => statusMap[s] || { text: s, cls: 'tag-done' }

async function loadData() {
  const [pRes, aRes, mRes] = await Promise.all([
    request.get('/projects'),
    request.get('/applications'),
    request.get('/members')
  ])
  projects.value = pRes.data.map(toProject)
  summaries.value = Object.fromEntries(
    pRes.data.map(p => [p.id, toSummary(p)])
  )
  // 后端没有「只看我的」参数，这里按当前操作人过滤
  applications.value = aRes.data
    .map(a => toApp(a, mRes.data))
    .filter(a => a.memberId === (me?.memberId ?? 1))
}

onMounted(async () => {
  try { await loadData() }
  catch (e) { alert('加载失败，请确认后端已启动：' + e.message) }
})

function openForm() {
  form.value = {
    useNewProject: projects.value.length === 0,
    projectId: projects.value[0]?.id ?? null,
    projectName: '新项目',
    projectTotal: 1000,
    purpose: '',
    amount: null
  }
  showForm.value = true
}

async function submitForm() {
  const f = form.value
  if (!f.purpose.trim()) return alert('请填写申请用途')
  if (!f.amount || f.amount <= 0) return alert('申请金额必须是大于 0 的整数')
  if (!f.useNewProject && !f.projectId) return alert('请选择一个项目')
  if (f.useNewProject) {
    if (!f.projectName.trim()) return alert('请填写新项目名称')
    if (!f.projectTotal || f.projectTotal < f.amount) {
      return alert('新项目总预算必须大于或等于申请金额')
    }
  }

  try {
    const common = {
      memberId: me?.memberId ?? 1,
      purpose: f.purpose.trim(),
      amount: f.amount
    }
    const resp = f.useNewProject
      ? await request.post('/applications/new-project', null, {
          params: { projectName: f.projectName.trim(), projectTotal: f.projectTotal, ...common }
        })
      : await request.post('/applications', null, {
          params: { projectId: f.projectId, ...common }
        })
    alert(resp.data?.message || '提交成功，金额已冻结')
    showForm.value = false
    await loadData()
  } catch (e) {
    alert(e.message || '提交失败，请确认后端已启动')
  }
}

function openDetail(item) { selected.value = item }
function projectName(id) {
  return projects.value.find(p => p.id === id)?.name ?? '未知项目'
}

function goLogin() {
  clearToken()
  router.push('/login')
}

async function cancelApplication(id) {
  const reason = prompt('取消原因：')
  if (reason === null) return
  if (!reason.trim()) return alert('请填写取消原因')
  try {
    await request.post('/applications/' + id + '/cancel', null, {
      params: { reason: reason.trim(), operatorId: operatorId() }
    })
    await loadData()
  } catch (e) {
    alert(e.message || '取消失败')
  }
}
</script>
<style scoped>
/* 成员页单独用 bg.jpg（摸肚子），覆盖 role.css 里角色页共用的 bg1.jpg */
.role-page {
  min-height: 100vh;
  background-color: var(--bg);
  background-image:
    linear-gradient(rgba(250, 246, 238, 0.6), rgba(250, 246, 238, 0.6)),
    url('/bg.jpg');
  background-size: cover;
  background-position: center;
  background-repeat: no-repeat;
}
</style>
<template>
  <!-- 管理员页：查看项目与成员；新增成员、在提交申请时自动新建项目 -->
  <div class="role-page">
    <header class="role-header">
      <div>
        <h1 class="role-title">管理员（本地演示）</h1>
        <p class="role-sub">维护项目与成员，不参与审批和结算</p>
      </div>
      <button class="btn btn-ghost" type="button" @click="goLogin">切换操作人</button>
    </header>

    <section class="cards">
      <div class="card">
        <p class="card-label">项目数量</p>
        <p class="card-value">{{ projects.length }}</p>
      </div>
      <div class="card">
        <p class="card-label">成员数量</p>
        <p class="card-value">{{ users.length }}</p>
      </div>
    </section>

    <!-- 项目列表 -->
    <section>
      <div class="section-head">
        <h2 class="section-title">项目</h2>
        <button class="btn btn-sm" type="button" @click="openProjectForm">新建项目</button>
      </div>
      <table class="table">
        <thead>
          <tr><th>编号</th><th>项目名称</th><th>总预算</th><th>可用</th><th>冻结</th><th>已用</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in projects" :key="item.id">
            <td>#{{ item.id }}</td>
            <td>{{ item.name }}</td>
            <td>¥ {{ money(item.budget) }}</td>
            <td>¥ {{ money(item.available) }}</td>
            <td>¥ {{ money(item.frozen) }}</td>
            <td>¥ {{ money(item.used) }}</td>
          </tr>
          <tr v-if="!projects.length">
            <td colspan="6" style="color: var(--text-muted)">暂无项目，可用「新建项目」自动发一个新编号。</td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- 成员列表 -->
    <section style="margin-top: 28px">
      <div class="section-head">
        <h2 class="section-title">成员与角色</h2>
        <button class="btn btn-sm" type="button" @click="openUserForm">新增成员</button>
      </div>
      <table class="table">
        <thead>
          <tr><th>编号</th><th>姓名</th><th>角色</th><th>学号</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in users" :key="item.id">
            <td>#{{ item.id }}</td>
            <td>{{ item.username }}</td>
            <td>{{ roleMap[item.role] || item.role }}</td>
            <td>{{ item.studentId || '—' }}</td>
          </tr>
          <tr v-if="!users.length">
            <td colspan="4" style="color: var(--text-muted)">暂无成员</td>
          </tr>
        </tbody>
      </table>
      <p class="card-hint">后端成员是全局的，新增成员时指定要加入的项目编号。</p>
    </section>

    <!-- 弹窗：新建项目（后端要求同时提交一张申请单） -->
    <div class="modal-mask" v-if="showProjectForm">
      <div class="modal">
        <h2 class="section-title">新建项目</h2>
        <p class="card-hint">后端把「建项目」和「提交首张申请」放在同一事务里，所以还要填用途和金额。</p>

        <label class="field">
          项目名称
          <input v-model="projectForm.name" type="text" placeholder="例如：人工智能实验室">
        </label>
        <label class="field">
          总预算（元）
          <input v-model.number="projectForm.total" type="number" min="1">
        </label>
        <label class="field">
          首张申请用途
          <input v-model="projectForm.purpose" type="text" placeholder="例如：设备采购">
        </label>
        <label class="field">
          首张申请金额（元）
          <input v-model.number="projectForm.amount" type="number" min="1">
        </label>
        <label class="field">
          申请人
          <select v-model.number="projectForm.memberId">
            <option v-for="u in users" :key="u.id" :value="u.id">{{ u.username }}</option>
          </select>
        </label>

        <div class="modal-actions">
          <button class="btn btn-ghost" type="button" @click="showProjectForm = false">取消</button>
          <button class="btn" type="button" @click="submitProject">创建</button>
        </div>
      </div>
    </div>

    <!-- 弹窗：新增成员 -->
    <div class="modal-mask" v-if="showUserForm">
      <div class="modal">
        <h2 class="section-title">新增成员</h2>

        <label class="field">
          姓名
          <input v-model="userForm.name" type="text">
        </label>
        <label class="field">
          角色
          <select v-model="userForm.role">
            <option value="MEMBER">成员</option>
            <option value="TEACHER">老师</option>
            <option value="FINANCE">财务</option>
          </select>
        </label>
        <label class="field">
          学号（可选）
          <input v-model="userForm.studentId" type="text">
        </label>
        <label class="field">
          加入项目编号
          <input v-model.number="userForm.projectId" type="number" min="1">
        </label>

        <div class="modal-actions">
          <button class="btn btn-ghost" type="button" @click="showUserForm = false">取消</button>
          <button class="btn" type="button" @click="submitUser">添加</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { ref, onMounted } from 'vue'
import request from '../api/request'
import { clearToken } from '../auth'
import { toProject, toUser, money } from '../api/adapt'

const router = useRouter()
const projects = ref([])
const users = ref([])
const showProjectForm = ref(false)
const showUserForm = ref(false)

const projectForm = ref({ name: '', total: 1000, purpose: '', amount: null, memberId: 1 })
const userForm = ref({ name: '', role: 'MEMBER', studentId: '', projectId: 1 })

const roleMap = { Member: '成员', Teacher: '老师', Finance: '财务' }

async function loadData() {
  const [pRes, uRes] = await Promise.all([
    request.get('/projects'),
    request.get('/members')
  ])
  projects.value = pRes.data.map(toProject)
  users.value = uRes.data.map(toUser)
}

onMounted(async () => {
  try { await loadData() }
  catch (e) { alert('加载失败，请确认后端已启动：' + e.message) }
})

function openProjectForm() {
  projectForm.value = {
    name: '',
    total: 1000,
    purpose: '',
    amount: null,
    memberId: users.value[0]?.id ?? 1
  }
  showProjectForm.value = true
}

async function submitProject() {
  const f = projectForm.value
  if (!f.name.trim()) return alert('请填写项目名称')
  if (!f.purpose.trim()) return alert('请填写首张申请用途')
  if (!f.amount || f.amount <= 0) return alert('申请金额必须大于 0')
  if (!f.total || f.total < f.amount) return alert('总预算必须大于或等于申请金额')

  try {
    const resp = await request.post('/applications/new-project', null, {
      params: {
        projectName: f.name.trim(),
        projectTotal: f.total,
        memberId: f.memberId,
        purpose: f.purpose.trim(),
        amount: f.amount
      }
    })
    alert(resp.data?.message || '项目已创建')
    showProjectForm.value = false
    await loadData()
  } catch (e) { alert(e.message || '创建失败') }
}

function openUserForm() {
  userForm.value = {
    name: '',
    role: 'MEMBER',
    studentId: '',
    projectId: projects.value[0]?.id ?? 1
  }
  showUserForm.value = true
}

async function submitUser() {
  const f = userForm.value
  if (!f.name.trim()) return alert('请填写姓名')
  if (!f.projectId || f.projectId < 1) return alert('请填写有效的项目编号')

  try {
    await request.post('/members', null, {
      params: {
        projectId: f.projectId,
        name: f.name.trim(),
        role: f.role,
        studentId: f.studentId.trim()
      }
    })
    alert('成员已添加')
    showUserForm.value = false
    await loadData()
  } catch (e) { alert(e.message || '添加失败') }
}

function goLogin() {
  clearToken()
  router.push('/login')
}
</script>

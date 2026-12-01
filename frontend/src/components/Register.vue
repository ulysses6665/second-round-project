<template>
  <div class="auth-page">
    <button class="back-login-btn" type="button" @click="router.push('/login')">返回</button>
    <h1>新增成员</h1>

    <p class="login-tip">
      后端没有账号密码，这里新增的是一条成员记录。<br>
      角色只能是成员 / 老师 / 财务；成员会同时加入指定的项目。
    </p>

    <h3 class="h3-login">姓名</h3>
    <input class="login-input" v-model="form.name" placeholder="例如：小张">

    <h3 class="h3-login">角色</h3>
    <select class="login-input" v-model="form.role">
      <option value="MEMBER">成员</option>
      <option value="TEACHER">老师</option>
      <option value="FINANCE">财务</option>
    </select>

    <h3 class="h3-login">学号（可选）</h3>
    <input class="login-input" v-model="form.studentId" placeholder="可以留空">

    <h3 class="h3-login">加入项目编号</h3>
    <input class="login-input" v-model.number="form.projectId" type="number" min="1">

    <button class="submit-btn" type="button" @click="submit">添加成员</button>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import request from '../api/request'

const router = useRouter()
const form = ref({ name: '', role: 'MEMBER', studentId: '', projectId: 1 })

async function submit() {
  if (!form.value.name.trim()) return alert('请填写姓名')
  if (!form.value.projectId || form.value.projectId < 1) return alert('请填写有效的项目编号')

  try {
    await request.post('/members', null, {
      params: {
        projectId: form.value.projectId,
        name: form.value.name.trim(),
        role: form.value.role,
        studentId: form.value.studentId.trim()
      }
    })
    alert('成员已添加，回到操作人列表就能看到')
    router.push('/login')
  } catch (e) {
    alert(e.message || '添加失败，请确认后端已启动')
  }
}
</script>

<style scoped>
  /* scoped：避免和 Login.vue 的同名样式互相覆盖 */

  /* 页面右下角放 bg3.jpg（功夫姿势），multiply 让白底融入米白底 */
  .auth-page {
    min-height: 100vh;
    padding-bottom: 48px;
    background-color: var(--bg);
    background-image: url('/bg3.jpg');
    background-size: 300px auto;
    background-position: right 24px bottom 24px;
    background-repeat: no-repeat;
    background-blend-mode: multiply;
  }

  .h3-login {
    color: var(--text-h);
  }

  /* 右上角「返回」：暖棕描边 */
  .back-login-btn {
    position: fixed;
    top: 20px;
    right: 20px;
    padding: 8px 18px;
    font: inherit;
    font-size: 14px;
    color: #6b4f2f;
    background: var(--surface);
    border: 1px solid #d8c4a6;
    border-radius: 8px;
    cursor: pointer;
    transition: background 0.15s, border-color 0.15s, color 0.15s, transform 0.08s;
  }

  .back-login-btn:hover {
    background: #f3e9d8;
    border-color: #b98a55;
    color: #4a3320;
  }

  .back-login-btn:active {
    background: #e8d8bd;
    transform: translateY(1px);
  }

  .back-login-btn:focus-visible {
    outline: 2px solid #b98a55;
    outline-offset: 2px;
  }

  .login-input {
    display: block;
    width: 240px;
    height: 42px;
    margin: 8px auto 0;
    box-sizing: border-box;
    padding: 0 10px;
    font: inherit;
    font-size: 15px;
    text-align: left;
    color: var(--text-h);
    background: var(--surface);
    border: 1px solid var(--border);
    border-radius: 8px;
    outline: none;
    transition: border-color 0.15s, box-shadow 0.15s;
  }

  .login-input:focus {
    border-color: #b98a55;
    box-shadow: 0 0 0 3px rgba(185, 138, 85, 0.18);
  }

  .login-tip {
    max-width: 560px;
    margin: 12px auto;
    font-size: 13px;
    line-height: 1.7;
    color: var(--text-muted);
  }

  /* 主按钮「添加成员」：与登录页「进入」同款暖棕实心 */
  .submit-btn {
    display: block;
    width: 240px;
    height: 44px;
    margin: 24px auto 0;
    box-sizing: border-box;
    font: inherit;
    font-size: 15px;
    font-weight: 500;
    letter-spacing: 0.5px;
    color: #fffdf8;
    background: #7a5836;
    border: 1px solid #7a5836;
    border-radius: 8px;
    cursor: pointer;
    transition: background 0.15s, border-color 0.15s, box-shadow 0.15s, transform 0.08s;
  }

  .submit-btn:hover {
    background: #5f432a;
    border-color: #5f432a;
    box-shadow: 0 4px 12px rgba(90, 64, 38, 0.22);
  }

  .submit-btn:active {
    background: #4a3320;
    border-color: #4a3320;
    transform: translateY(1px);
    box-shadow: none;
  }

  .submit-btn:focus-visible {
    outline: 2px solid #b98a55;
    outline-offset: 2px;
  }
</style>

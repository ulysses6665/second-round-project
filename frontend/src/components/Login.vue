<template>
  <div class="auth-page">
    <!-- 后端没有登录系统：选一个人 = 声明「现在是这个人在操作」 -->
    <button class="register-btn" type="button" @click="router.push('/register')">新增成员</button>

    <!-- 右上角彩蛋按钮：点击弹出奶娃图片 -->
    <button class="egg-btn" type="button" @click="showEgg = true">点击领取一只萌萌的奶娃</button>

    <h1>{{ title }}</h1>

    <h3 class="h3-login">请选择你的角色</h3>
    <select class="login-input" v-model.number="selectedId">
        <option v-for="m in members" :key="m.memberId" :value="m.memberId">
            #{{ m.memberId }} {{ m.name }}（{{ roleText(m.role) }}）
        </option>
    </select>

    <button class="enter-btn" type="button" @click="enter">进入</button>
    <button class="admin-btn" type="button" @click="enterAdmin">管理员</button>

    <!-- 彩蛋弹窗：点任意处关闭 -->
    <div class="egg-mask" v-if="showEgg" @click="showEgg = false">
      <img class="egg-img" src="/easter-egg.jpg" alt="萌萌的奶娃" />
      <p class="egg-tip">点击任意处关闭</p>
    </div>
  </div>
</template>

<script setup>
    import { ref, onMounted } from 'vue'
    import { useRouter } from 'vue-router'
    import request from '../api/request'
    import { setCurrentMember } from '../auth'
    import { roleText } from '../api/adapt'

    const router = useRouter()
    const title = ref('前端演示')
    const members = ref([])
    const selectedId = ref(null)
    const showEgg = ref(false)

    // 后端角色是大写，页面路由按角色分开
    const roleRoutes = {
        MEMBER: '/member',
        TEACHER: '/teacher',
        FINANCE: '/finance'
    }

    onMounted(async () => {
        try {
            const res = await request.get('/members')
            members.value = res.data
            selectedId.value = res.data.find(m => m.role === 'MEMBER')?.memberId
                ?? res.data[0]?.memberId ?? null
        } catch (e) {
            alert('成员加载失败，请确认后端已启动：' + e.message)
        }
    })

    function enter() {
        const m = members.value.find(x => x.memberId === selectedId.value)
        if (!m) return alert('请先选择一个成员')
        setCurrentMember(m)
        const target = roleRoutes[m.role]
        if (!target) return alert('这个角色没有对应页面：' + m.role)
        router.push(target)
    }

    // 管理员页只是查看项目/成员，后端没有 ADMIN 角色，本地记一个凭证即可
    function enterAdmin() {
        const m = members.value.find(x => x.memberId === selectedId.value) || members.value[0]
        if (m) setCurrentMember(m)
        router.push('/admin')
    }
</script>

<style scoped>
    /* scoped：避免和 Register.vue 的同名样式互相覆盖 */

    /* 页面右下角放 bg2.jpg（猫耳吐舌），multiply 让白底融入米白底 */
    .auth-page {
        min-height: 100vh;
        padding-bottom: 48px;
        background-color: var(--bg);
        background-image: url('/bg2.jpg');
        background-size: 300px auto;
        background-position: right 24px bottom 24px;
        background-repeat: no-repeat;
        background-blend-mode: multiply;
    }

    .h3-login {
        color: var(--text-h);
    }

    /* 下拉框与下方按钮统一 240px 宽，左边缘对齐 */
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

    /* 主按钮「进入」：暖棕实心，尺寸加高 */
    .enter-btn {
        display: block;
        width: 240px;
        height: 44px;
        margin: 20px auto 0;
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

    .enter-btn:hover {
        background: #5f432a;
        border-color: #5f432a;
        box-shadow: 0 4px 12px rgba(90, 64, 38, 0.22);
    }

    .enter-btn:active {
        background: #4a3320;
        border-color: #4a3320;
        transform: translateY(1px);
        box-shadow: none;
    }

    .enter-btn:focus-visible {
        outline: 2px solid #b98a55;
        outline-offset: 2px;
    }

    .enter-btn:disabled {
        background: #c9b9a3;
        border-color: #c9b9a3;
        cursor: not-allowed;
    }

    /* 次按钮「管理员」：米白底 + 暖棕描边，与上方控件同宽 */
    .admin-btn {
        display: block;
        width: 240px;
        height: 40px;
        margin: 12px auto 0;
        padding: 0 12px;
        box-sizing: border-box;
        font: inherit;
        font-size: 13px;
        color: #6b4f2f;
        background: var(--surface);
        border: 1px solid #d8c4a6;
        border-radius: 8px;
        cursor: pointer;
        transition: background 0.15s, border-color 0.15s, color 0.15s, transform 0.08s;
    }

    .admin-btn:hover {
        background: #f3e9d8;
        border-color: #b98a55;
        color: #4a3320;
    }

    .admin-btn:active {
        background: #e8d8bd;
        transform: translateY(1px);
    }

    .admin-btn:focus-visible {
        outline: 2px solid #b98a55;
        outline-offset: 2px;
    }

    /* 左上角「新增成员」：次要操作，描边样式，位置不变 */
    .register-btn {
        position: fixed;
        top: 20px;
        left: 20px;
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

    .register-btn:hover {
        background: #f3e9d8;
        border-color: #b98a55;
        color: #4a3320;
    }

    .register-btn:active {
        background: #e8d8bd;
        transform: translateY(1px);
    }

    .register-btn:focus-visible {
        outline: 2px solid #b98a55;
        outline-offset: 2px;
    }

    /* ========== 右上角彩蛋 ========== */

    .egg-btn {
        position: fixed;
        top: 20px;
        right: 20px;
        padding: 8px 16px;
        font: inherit;
        font-size: 13px;
        font-weight: 500;
        color: #4a3320;
        background: linear-gradient(135deg, #f6d98a, #e8b45c);
        border: 1px solid #c99347;
        border-radius: 999px;
        cursor: pointer;
        box-shadow: 0 3px 10px rgba(146, 100, 40, 0.22);
        transition: transform 0.15s, box-shadow 0.15s, filter 0.15s;
    }

    .egg-btn:hover {
        transform: translateY(-2px) scale(1.03);
        box-shadow: 0 6px 16px rgba(146, 100, 40, 0.3);
        filter: brightness(1.05);
    }

    .egg-btn:active {
        transform: translateY(0) scale(1);
    }

    .egg-btn:focus-visible {
        outline: 2px solid #b98a55;
        outline-offset: 2px;
    }

    /* 点击后铺满窗口展示彩蛋图，点任意处关闭 */
    .egg-mask {
        position: fixed;
        inset: 0;
        z-index: 60;
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 14px;
        background: rgba(59, 47, 36, 0.78);
        cursor: pointer;
    }

    .egg-img {
        max-width: min(88vw, 420px);
        max-height: 76vh;
        border-radius: 18px;
        box-shadow: 0 20px 60px rgba(0, 0, 0, 0.35);
    }

    .egg-tip {
        margin: 0;
        font-size: 13px;
        color: #fffdf8;
        opacity: 0.85;
    }

    /* 窄屏时缩小彩蛋按钮，避免和左上角「新增成员」挤在一起 */
    @media (max-width: 480px) {
        .egg-btn {
            font-size: 11px;
            padding: 6px 10px;
        }
    }
</style>

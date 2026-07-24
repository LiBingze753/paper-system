<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { changePassword, currentUser, logout } from '../store/db'

const router = useRouter()
const user = computed(() => currentUser())

const roleLabel = { admin: '管理员', student: '学生', teacher: '教师' }

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirm: '',
})

function onLogout() {
  logout()
  router.push('/login')
}

function openPwd() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirm = ''
  pwdVisible.value = true
}

async function submitPwd() {
  if (pwdLoading.value) return
  if (!pwdForm.oldPassword) {
    ElMessage.warning('请输入原密码')
    return
  }
  if (!pwdForm.newPassword || pwdForm.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdLoading.value = true
  try {
    await changePassword(pwdForm.oldPassword, pwdForm.newPassword)
    ElMessage.success('密码已修改，请重新登录')
    pwdVisible.value = false
    logout()
    router.push('/login')
  } catch (e) {
    ElMessage.error(e.message || '修改失败')
  } finally {
    pwdLoading.value = false
  }
}
</script>

<template>
  <div class="shell">
    <aside class="side">
      <div class="brand">
        <div class="mark">论</div>
        <div>
          <strong>论文文档系统</strong>
          <p>在线写作与批阅</p>
        </div>
      </div>
      <p class="nav-label">目录</p>
      <nav>
        <router-link v-if="user?.role === 'admin'" to="/users">用户管理</router-link>
        <router-link v-if="user?.role === 'admin'" to="/colleges">学院管理</router-link>
        <router-link v-if="user?.role === 'admin'" to="/templates">论文模板</router-link>
        <router-link v-if="user?.role === 'student'" to="/papers">我的论文</router-link>
        <router-link v-if="user?.role === 'student'" to="/papers/new">创建论文</router-link>
        <router-link v-if="user?.role === 'teacher'" to="/reviews/pending">待我批阅</router-link>
        <router-link v-if="user?.role !== 'admin'" to="/templates">模板查看</router-link>
      </nav>
    </aside>
    <div class="main">
      <header class="top">
        <div class="who">
          <span class="name">{{ user?.name }}</span>
          <span class="role">{{ roleLabel[user?.role] || user?.role }}</span>
        </div>
        <div class="actions">
          <el-button plain @click="openPwd">修改密码</el-button>
          <el-button type="primary" plain @click="onLogout">退出</el-button>
        </div>
      </header>
      <main class="content">
        <router-view />
      </main>
    </div>

    <el-dialog v-model="pwdVisible" title="修改密码" width="400px" destroy-on-close>
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="原密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input
            v-model="pwdForm.confirm"
            type="password"
            show-password
            autocomplete="new-password"
            @keyup.enter="submitPwd"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPwd">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.shell {
  display: grid;
  grid-template-columns: 232px 1fr;
  min-height: 100vh;
}

.side {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 28px 18px 20px;
  color: #e8ebe3;
  background:
    linear-gradient(180deg, #1a2332 0%, #243542 55%, #2c4a52 100%);
  box-shadow: inset -1px 0 0 rgba(232, 235, 227, 0.06);
}

.brand {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 36px;
}

.brand strong {
  display: block;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.brand p {
  margin: 4px 0 0;
  font-size: 12px;
  letter-spacing: 0.16em;
  opacity: 0.65;
}

.mark {
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(232, 235, 227, 0.35);
  border-radius: 4px;
  font-family: "Noto Serif SC", serif;
  font-size: 20px;
  font-weight: 600;
  background: rgba(232, 235, 227, 0.06);
}

.nav-label {
  margin: 0 12px 10px;
  font-size: 11px;
  letter-spacing: 0.32em;
  color: rgba(232, 235, 227, 0.45);
}

nav {
  display: grid;
  gap: 4px;
}

nav a {
  padding: 11px 12px;
  border-radius: 6px;
  color: rgba(232, 235, 227, 0.82);
  letter-spacing: 0.08em;
  transition: background 0.2s, color 0.2s;
}

nav a.router-link-active,
nav a:hover {
  background: rgba(232, 235, 227, 0.1);
  color: #fff;
}

.main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14px 28px;
  background: rgba(250, 251, 248, 0.78);
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(8px);
}

.who {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.name {
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.06em;
}

.role {
  font-size: 12px;
  letter-spacing: 0.12em;
  color: var(--muted);
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 999px;
}

.actions {
  display: flex;
  gap: 8px;
}

.content {
  padding: 28px;
  animation: fade 0.35s ease-out;
}

@keyframes fade {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 800px) {
  .shell {
    grid-template-columns: 1fr;
  }
  .side {
    padding-bottom: 12px;
  }
  .content {
    padding: 20px 16px;
  }
}
</style>

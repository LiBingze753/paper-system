<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../store/db'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({
  username: '',
  password: '',
})

async function submit() {
  if (loading.value) return
  loading.value = true
  try {
    const user = await login(String(form.username || '').trim(), String(form.password || ''))
    ElMessage.success(`欢迎，${user.name}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/templates'
    await router.replace(redirect || '/templates')
  } catch (e) {
    console.error(e)
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <aside class="folio">
      <div class="folio-inner">
        <p class="seal">文稿</p>
        <h1>在线论文文档<br />自动生成系统</h1>
        <p class="verse">模板规范 · 权限分明 · 文稿有序</p>
        <div class="rule" />
        <p class="colophon">学院模板与账户管理</p>
      </div>
    </aside>
    <main class="login-main">
      <div class="auth-card">
        <h2>登　录</h2>
        <el-form label-position="top" @submit.prevent>
          <el-form-item label="账号">
            <el-input v-model="form.username" autocomplete="username" @keyup.enter="submit" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" :loading="loading" class="submit" @click="submit">
            进入系统
          </el-button>
        </el-form>
        <p class="auth-foot">
          学生没有账号？
          <router-link to="/register">去注册</router-link>
        </p>
      </div>
    </main>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
}

.folio {
  position: relative;
  display: grid;
  place-items: center;
  padding: 48px;
  color: #e8ebe3;
  background:
    linear-gradient(160deg, rgba(26, 35, 50, 0.92), rgba(44, 74, 82, 0.88)),
    radial-gradient(circle at 30% 20%, rgba(232, 235, 227, 0.12), transparent 40%),
    #1a2332;
  overflow: hidden;
}

.folio::before {
  content: "論";
  position: absolute;
  right: -4%;
  bottom: -8%;
  font-family: "Noto Serif SC", serif;
  font-size: clamp(180px, 28vw, 320px);
  font-weight: 700;
  line-height: 1;
  color: rgba(232, 235, 227, 0.04);
  pointer-events: none;
  user-select: none;
}

.folio-inner {
  position: relative;
  max-width: 420px;
  animation: rise 0.7s ease-out both;
}

.seal {
  display: inline-block;
  margin: 0 0 20px;
  padding: 4px 10px;
  border: 1px solid rgba(232, 235, 227, 0.35);
  font-size: 12px;
  letter-spacing: 0.35em;
  color: rgba(232, 235, 227, 0.75);
}

.folio h1 {
  margin: 0;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: clamp(34px, 4.2vw, 48px);
  font-weight: 600;
  line-height: 1.35;
  letter-spacing: 0.08em;
}

.verse {
  margin: 22px 0 0;
  font-size: 15px;
  letter-spacing: 0.18em;
  color: rgba(232, 235, 227, 0.72);
}

.rule {
  width: 56px;
  height: 2px;
  margin: 28px 0 18px;
  background: rgba(232, 235, 227, 0.45);
}

.colophon {
  margin: 0;
  font-size: 13px;
  letter-spacing: 0.12em;
  color: rgba(232, 235, 227, 0.55);
}

.login-main {
  display: grid;
  place-items: center;
  padding: 40px 24px;
  animation: rise 0.7s ease-out 0.08s both;
}

.auth-card {
  width: min(380px, 100%);
}

.submit {
  width: 100%;
  margin-top: 4px;
  letter-spacing: 0.2em;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
  }
  .folio {
    min-height: 280px;
    padding: 36px 24px;
  }
  .folio::before {
    font-size: 160px;
  }
}
</style>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listRegisterColleges, register } from '../store/db'

const router = useRouter()
const loading = ref(false)
const colleges = ref([])
const form = reactive({
  username: '',
  password: '',
  confirm: '',
  name: '',
  collegeId: null,
})

onMounted(async () => {
  try {
    colleges.value = await listRegisterColleges()
  } catch (e) {
    ElMessage.error(e.message || '加载学院失败')
  }
})

async function submit() {
  if (loading.value) return
  const username = String(form.username || '').trim()
  const name = String(form.name || '').trim()
  if (!username || !name) {
    ElMessage.warning('请填写账号和姓名')
    return
  }
  if (!form.collegeId) {
    ElMessage.warning('请选择学院')
    return
  }
  if (!form.password || form.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  if (form.password !== form.confirm) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await register({
      username,
      password: form.password,
      name,
      collegeId: form.collegeId,
    })
    ElMessage.success('注册成功，请登录')
    await router.replace('/login')
  } catch (e) {
    ElMessage.error(e.message || '注册失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-shell">
    <div class="auth-card">
      <p class="kicker">学生入册</p>
      <h2>注　册</h2>
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="账号">
          <el-input v-model="form.username" autocomplete="username" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.name" autocomplete="name" />
        </el-form-item>
        <el-form-item label="学院">
          <el-select v-model="form.collegeId" placeholder="选择学院" filterable style="width: 100%">
            <el-option
              v-for="c in colleges"
              :key="c.id"
              :label="`${c.name}（${c.code}）`"
              :value="c.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input
            v-model="form.confirm"
            type="password"
            show-password
            autocomplete="new-password"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="submit" @click="submit">
          完成注册
        </el-button>
      </el-form>
      <p class="auth-foot">
        已有账号？
        <router-link to="/login">去登录</router-link>
      </p>
    </div>
  </div>
</template>

<style scoped>
.kicker {
  margin: 0 0 8px;
  text-align: center;
  font-size: 12px;
  letter-spacing: 0.35em;
  color: var(--muted);
}

.submit {
  width: 100%;
  margin-top: 4px;
  letter-spacing: 0.2em;
}
</style>

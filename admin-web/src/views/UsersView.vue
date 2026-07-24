<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listUsers,
  saveUser,
  removeUser,
  setUserStatus,
  resetUserPassword,
  listColleges,
} from '../store/db'

const rows = ref([])
const colleges = ref([])
const filter = reactive({ role: '', collegeId: '', status: '' })
const dialog = ref(false)
const pwdDialog = ref(false)
const pwdTarget = ref(null)
const newPassword = ref('')

const form = reactive({
  id: null,
  username: '',
  password: '',
  name: '',
  role: 'student',
  collegeId: null,
  status: 'enabled',
})

const collegeMap = computed(() => {
  const m = {}
  for (const c of colleges.value) m[c.id] = c.name
  return m
})

const roleLabel = { admin: '管理员', student: '学生', teacher: '教师' }

async function refresh() {
  try {
    rows.value = await listUsers({
      role: filter.role || undefined,
      collegeId: filter.collegeId || undefined,
      status: filter.status || undefined,
    })
  } catch (e) {
    ElMessage.error(e.message || '加载失败')
  }
}

async function loadColleges() {
  colleges.value = await listColleges()
}

function openCreate() {
  Object.assign(form, {
    id: null,
    username: '',
    password: '',
    name: '',
    role: 'student',
    collegeId: colleges.value[0]?.id ?? null,
    status: 'enabled',
  })
  dialog.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    username: row.username,
    password: '',
    name: row.name,
    role: row.role,
    collegeId: row.collegeId,
    status: row.status || 'enabled',
  })
  dialog.value = true
}

async function submit() {
  if (!form.name.trim() || (!form.id && !form.username.trim())) {
    ElMessage.warning('请填写必要信息')
    return
  }
  if (!form.id && (!form.password || form.password.length < 6)) {
    ElMessage.warning('新建用户密码至少 6 位')
    return
  }
  if (form.role !== 'admin' && !form.collegeId) {
    ElMessage.warning('学生/教师必须选择学院')
    return
  }
  try {
    await saveUser({
      id: form.id,
      username: form.username.trim(),
      password: form.password,
      name: form.name.trim(),
      role: form.role,
      collegeId: form.role === 'admin' ? null : form.collegeId,
      status: form.status,
    })
    ElMessage.success('已保存')
    dialog.value = false
    await refresh()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  }
}

async function toggleStatus(row) {
  const next = row.status === 'enabled' ? 'disabled' : 'enabled'
  try {
    await setUserStatus(row.id, next)
    ElMessage.success(next === 'enabled' ? '已启用' : '已停用')
    await refresh()
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  }
}

function openPwd(row) {
  pwdTarget.value = row
  newPassword.value = ''
  pwdDialog.value = true
}

async function submitPwd() {
  if (!newPassword.value || newPassword.value.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  try {
    await resetUserPassword(pwdTarget.value.id, newPassword.value)
    ElMessage.success('密码已重置')
    pwdDialog.value = false
  } catch (e) {
    ElMessage.error(e.message || '重置失败')
  }
}

async function onRemove(row) {
  try {
    await ElMessageBox.confirm(`确认删除用户「${row.username}」？`, '提示', { type: 'warning' })
    await removeUser(row.id)
    ElMessage.success('已删除')
    await refresh()
  } catch (e) {
    if (e !== 'cancel' && e?.message) ElMessage.error(e.message)
  }
}

onMounted(async () => {
  await loadColleges()
  await refresh()
})
</script>

<template>
  <div>
    <header class="page-head">
      <p class="page-kicker">账户</p>
      <h1 class="page-title">用户管理</h1>
    </header>

    <div class="panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-select v-model="filter.role" clearable placeholder="角色" style="width: 120px" @change="refresh">
            <el-option label="管理员" value="admin" />
            <el-option label="学生" value="student" />
            <el-option label="教师" value="teacher" />
          </el-select>
          <el-select v-model="filter.collegeId" clearable placeholder="学院" style="width: 160px" @change="refresh">
            <el-option v-for="c in colleges" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-select v-model="filter.status" clearable placeholder="状态" style="width: 120px" @change="refresh">
            <el-option label="启用" value="enabled" />
            <el-option label="停用" value="disabled" />
          </el-select>
        </div>
        <div class="toolbar-right">
          <el-button @click="refresh">刷新</el-button>
          <el-button type="primary" @click="openCreate">新增用户</el-button>
        </div>
      </div>

      <el-table :data="rows" stripe empty-text="暂无用户">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column prop="name" label="姓名" />
        <el-table-column label="角色" width="100">
          <template #default="{ row }">{{ roleLabel[row.role] || row.role }}</template>
        </el-table-column>
        <el-table-column label="学院" width="160">
          <template #default="{ row }">
            {{ row.collegeId ? collegeMap[row.collegeId] || row.collegeId : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'enabled' ? 'success' : 'info'" effect="plain">
              {{ row.status === 'enabled' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openPwd(row)">重置密码</el-button>
            <el-button link @click="toggleStatus(row)">
              {{ row.status === 'enabled' ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="onRemove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑用户' : '新增用户'" width="460px">
      <el-form label-width="80px">
        <el-form-item label="账号">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="密码">
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role" style="width: 100%">
            <el-option label="管理员" value="admin" />
            <el-option label="学生" value="student" />
            <el-option label="教师" value="teacher" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.role !== 'admin'" label="学院">
          <el-select v-model="form.collegeId" style="width: 100%">
            <el-option v-for="c in colleges" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" value="enabled" />
            <el-option label="停用" value="disabled" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="pwdDialog" title="重置密码" width="400px">
      <el-form label-width="80px">
        <el-form-item label="账号">
          <span class="pwd-user">{{ pwdTarget?.username }}</span>
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="newPassword" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" @click="submitPwd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.pwd-user {
  font-family: "Noto Serif SC", serif;
  letter-spacing: 0.06em;
}
</style>

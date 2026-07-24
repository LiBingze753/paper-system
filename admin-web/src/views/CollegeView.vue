<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listColleges, removeCollege, saveCollege } from '../store/db'

const rows = ref([])
const dialog = ref(false)
const form = reactive({
  id: null,
  name: '',
  code: '',
  status: 'enabled',
})

async function refresh() {
  try {
    rows.value = await listColleges()
  } catch (e) {
    ElMessage.error(e.message || '加载失败')
  }
}

function openCreate() {
  Object.assign(form, { id: null, name: '', code: '', status: 'enabled' })
  dialog.value = true
}

function openEdit(row) {
  Object.assign(form, { ...row })
  dialog.value = true
}

async function submit() {
  if (!form.name.trim() || !form.code.trim()) {
    ElMessage.warning('请填写学院名称与编码')
    return
  }
  try {
    await saveCollege({
      id: form.id,
      name: form.name.trim(),
      code: form.code.trim().toUpperCase(),
      status: form.status,
    })
    ElMessage.success('已保存')
    dialog.value = false
    await refresh()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  }
}

async function onRemove(row) {
  try {
    await ElMessageBox.confirm(`确认删除学院「${row.name}」？`, '提示', { type: 'warning' })
    await removeCollege(row.id)
    ElMessage.success('已删除')
    await refresh()
  } catch (e) {
    if (e !== 'cancel' && e?.message) ElMessage.error(e.message)
  }
}

onMounted(refresh)
</script>

<template>
  <div>
    <header class="page-head">
      <p class="page-kicker">院系</p>
      <h1 class="page-title">学院管理</h1>
    </header>

    <div class="panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <span class="count">共 {{ rows.length }} 所学院</span>
        </div>
        <div class="toolbar-right">
          <el-button @click="refresh">刷新</el-button>
          <el-button type="primary" @click="openCreate">新增学院</el-button>
        </div>
      </div>
      <el-table :data="rows" stripe empty-text="暂无学院">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="学院名称" />
        <el-table-column prop="code" label="编码" width="120" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.status === 'enabled' ? 'success' : 'info'" effect="plain">
              {{ row.status === 'enabled' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="onRemove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑学院' : '新增学院'" width="420px">
      <el-form label-width="80px">
        <el-form-item label="名称">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="编码">
          <el-input v-model="form.code" placeholder="如 CS" />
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
  </div>
</template>

<style scoped>
.count {
  font-size: 13px;
  color: var(--muted);
  letter-spacing: 0.06em;
}
</style>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { PAPER_TYPES } from '../data/seed'
import { currentUser, listColleges, listTemplates, setTemplateStatus } from '../store/db'

const router = useRouter()
const user = currentUser()
const templates = ref([])
const colleges = ref([])
const filters = reactive({ collegeId: user?.role === 'student' ? user.collegeId || '' : '', paperType: '', status: '' })

const collegeMap = computed(() => Object.fromEntries(colleges.value.map((c) => [c.id, c.name])))
const typeMap = Object.fromEntries(PAPER_TYPES.map((t) => [t.value, t.label]))

async function refresh() {
  try {
    templates.value = await listTemplates(filters)
    colleges.value = await listColleges()
  } catch (e) {
    ElMessage.error(e.message || '加载失败')
  }
}

async function toggle(row) {
  if (user?.role !== 'admin') return
  const next = row.status === 'enabled' ? 'disabled' : 'enabled'
  try {
    await setTemplateStatus(row.id, next)
    ElMessage.success(next === 'enabled' ? '已启用' : '已停用')
    await refresh()
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  }
}

onMounted(refresh)
</script>

<template>
  <div>
    <header class="page-head">
      <p class="page-kicker">范本</p>
      <h1 class="page-title">论文模板</h1>
    </header>

    <div class="panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-tag v-if="user?.role === 'student'" type="warning" effect="plain">仅可查看本学院启用模板</el-tag>
          <span v-else class="count">共 {{ templates.length }} 份模板</span>
        </div>
        <div class="toolbar-right">
          <el-button @click="refresh">刷新</el-button>
          <el-button v-if="user?.role === 'admin'" type="primary" @click="router.push('/templates-new')">
            新建模板
          </el-button>
        </div>
      </div>

      <div class="template-filters">
        <el-select v-model="filters.collegeId" clearable :disabled="user?.role === 'student'" placeholder="全部学院" @change="refresh">
          <el-option v-for="college in colleges" :key="college.id" :value="college.id" :label="college.name" />
        </el-select>
        <el-select v-model="filters.paperType" clearable placeholder="全部论文类型" @change="refresh">
          <el-option v-for="item in PAPER_TYPES" :key="item.value" :value="item.value" :label="item.label" />
        </el-select>
        <el-select v-if="user?.role === 'admin'" v-model="filters.status" clearable placeholder="全部状态" @change="refresh">
          <el-option label="启用" value="enabled" /><el-option label="停用" value="disabled" />
        </el-select>
      </div>

      <el-table :data="templates" stripe empty-text="暂无模板">
        <el-table-column prop="name" label="模板名称" min-width="180" />
        <el-table-column label="学院" width="140">
          <template #default="{ row }">{{ collegeMap[row.collegeId] || '-' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ typeMap[row.paperType] || row.paperType }}</template>
        </el-table-column>
        <el-table-column prop="currentVersion" label="当前版本" width="110" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'enabled' ? 'success' : 'info'" effect="plain">
              {{ row.status === 'enabled' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/templates/${row.id}`)">查看</el-button>
            <el-button
              v-if="user?.role === 'admin'"
              link
              type="primary"
              @click="router.push(`/templates/${row.id}/edit`)"
            >
              编辑发布
            </el-button>
            <el-button v-if="user?.role === 'admin'" link @click="toggle(row)">
              {{ row.status === 'enabled' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.count {
  font-size: 13px;
  color: var(--muted);
  letter-spacing: 0.06em;
}
.template-filters{display:flex;gap:10px;margin:0 0 16px}.template-filters .el-select{width:190px}@media(max-width:700px){.template-filters{flex-direction:column}.template-filters .el-select{width:100%}}
</style>

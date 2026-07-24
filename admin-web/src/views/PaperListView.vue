<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/client'
import { PAPER_STATUS_LABELS, PAPER_TYPE_LABELS, paperTypeOf } from '../composables/paperRules'

const router = useRouter()
const papers = ref([])
const loading = ref(false)

async function refresh() {
  loading.value = true
  try { papers.value = await api.listPapers() || [] }
  catch (error) { ElMessage.error(error.message || '论文加载失败') }
  finally { loading.value = false }
}

async function removePaper(row) {
  try {
    await ElMessageBox.confirm(`确认删除《${row.title}》？`, '删除论文', { type: 'warning' })
    await api.deletePaper(row.id)
    ElMessage.success('论文已删除')
    await refresh()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message || '删除失败')
  }
}

async function exportPaper(row) {
  try {
    const blob = await api.exportDocx(row.id)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `${row.title || '论文'}.docx`
    link.click()
    URL.revokeObjectURL(url)
  } catch (error) { ElMessage.error(error.message || '导出失败') }
}

onMounted(refresh)
</script>

<template>
  <div>
    <header class="page-head">
      <p class="page-kicker">MY PAPERS</p>
      <h1 class="page-title">我的论文</h1>
      <p class="page-desc">课程、毕业与项目论文统一保存在这里。</p>
    </header>
    <section class="panel">
      <div class="toolbar">
        <span class="count">共 {{ papers.length }} 篇</span>
        <div class="toolbar-right">
          <el-button @click="refresh">刷新</el-button>
          <el-button type="primary" @click="router.push('/papers/new')">创建论文</el-button>
        </div>
      </div>
      <el-table v-loading="loading" :data="papers" stripe empty-text="还没有论文">
        <el-table-column prop="title" label="题目" min-width="220" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ PAPER_TYPE_LABELS[paperTypeOf(row)] || paperTypeOf(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 'returned' ? 'warning' : row.status === 'completed' ? 'success' : 'info'" effect="plain">
              {{ PAPER_STATUS_LABELS[row.status] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="最近更新" width="180" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/papers/${row.id}`)">查看/编辑</el-button>
            <el-button link @click="exportPaper(row)">导出 DOCX</el-button>
            <el-button link @click="router.push(`/papers/${row.id}/history`)">历史</el-button>
            <el-button v-if="['draft', 'returned'].includes(row.status)" link type="danger" @click="removePaper(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<style scoped>.count { color: var(--muted); font-size: 13px; }</style>

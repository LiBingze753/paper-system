<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'

const router = useRouter()
const papers = ref([])
const loading = ref(false)
async function load() {
  loading.value = true
  try { papers.value = await api.pendingReviews() || [] }
  catch (error) { ElMessage.error(error.message || '待批阅列表加载失败') }
  finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div>
    <header class="page-head"><p class="page-kicker">REVIEW QUEUE</p><h1 class="page-title">待我批阅</h1><p class="page-desc">仅显示分配给当前教师且已提交的课程论文。</p></header>
    <section class="panel">
      <div class="toolbar"><span class="count">{{ papers.length }} 篇待处理</span><el-button @click="load">刷新</el-button></div>
      <el-table v-loading="loading" :data="papers" stripe empty-text="当前没有待批阅论文">
        <el-table-column prop="title" label="论文题目" min-width="240" />
        <el-table-column prop="studentId" label="学生 ID" width="110" />
        <el-table-column label="提交时间" width="190"><template #default="{ row }">{{ row.submittedAt || row.updatedAt || '-' }}</template></el-table-column>
        <el-table-column label="操作" width="130"><template #default="{ row }"><el-button type="primary" link @click="router.push(`/reviews/${row.id}`)">进入批阅</el-button></template></el-table-column>
      </el-table>
    </section>
  </div>
</template>
<style scoped>.count{font-size:13px;color:var(--muted)}</style>

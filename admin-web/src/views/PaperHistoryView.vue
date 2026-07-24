<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'
import { reviewMessage } from '../composables/paperRules'

const route = useRoute()
const router = useRouter()
const paperId = Number(route.params.id)
const events = ref([])
const annotations = ref([])
const loading = ref(false)
const eventLabels = { snapshot: '提交快照', review: '教师批阅', status: '状态变更' }

function summary(item) {
  if (item.eventType === 'snapshot') return `生成第 ${item.versionNo} 版不可变快照`
  if (item.eventType === 'review') return reviewMessage(item)
  return `${item.statusBefore || '-'} → ${item.statusAfter || item.status || '-'}`
}

async function load() {
  loading.value = true
  try {
    const [history, comments] = await Promise.all([api.paperHistory(paperId), api.listAnnotations(paperId)])
    events.value = history || []
    annotations.value = comments || []
  }
  catch (error) { ElMessage.error(error.message || '历史加载失败') }
  finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div class="history-page">
    <header class="page-head"><p class="page-kicker">TIMELINE</p><h1 class="page-title">提交与批阅历史</h1><p class="page-desc">每次提交、退回和通过均在服务端保留记录。</p></header>
    <section class="panel" v-loading="loading">
      <el-timeline v-if="events.length">
        <el-timeline-item v-for="(item, index) in events" :key="`${item.eventType}-${item.time}-${index}`" :timestamp="item.time" placement="top" :type="item.eventType === 'review' ? 'primary' : 'info'">
          <div class="event-card"><strong>{{ eventLabels[item.eventType] || item.eventType }}</strong><p>{{ summary(item) }}</p></div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无提交或批阅记录" />
      <el-divider v-if="annotations.length" content-position="left">教师批注</el-divider>
      <div v-if="annotations.length" class="annotation-history">
        <article v-for="item in annotations" :key="item.id">
          <span>快照 v{{ item.snapshotVersion }}</span>
          <blockquote v-if="item.selectedText">“{{ item.selectedText }}”</blockquote>
          <small v-else>章节 {{ item.chapterId }} 的章节级意见</small>
          <p>{{ item.content }}</p>
        </article>
      </div>
      <el-button @click="router.back()">返回</el-button>
    </section>
  </div>
</template>

<style scoped>.history-page{max-width:900px;margin:0 auto}.event-card{padding:12px 16px;border:1px solid var(--line);border-radius:8px;background:#fff}.event-card p{margin:6px 0 0;color:var(--muted)}.annotation-history{display:grid;gap:10px;margin-bottom:18px}.annotation-history article{padding:12px 16px;border-left:3px solid var(--brand);background:var(--paper)}.annotation-history span,.annotation-history small{color:var(--muted);font-size:12px}.annotation-history blockquote{margin:8px 0;padding:8px;background:#fff8dc}.annotation-history p{margin:6px 0 0}</style>

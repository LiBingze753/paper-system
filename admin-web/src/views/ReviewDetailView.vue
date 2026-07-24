<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/client'
import SnapshotAnnotator from '../components/review/SnapshotAnnotator.vue'

const route = useRoute()
const router = useRouter()
const paperId = Number(route.params.paperId)
const detail = ref({ paper: {}, content: null, annotations: [], reviews: [] })
const loading = ref(false)
const activeChapterId = ref(null)
const annotation = reactive({ chapterId: '', content: '', rangeStart: null, rangeEnd: null, selectedText: '' })
const review = reactive({ score: null, grade: '', comment: '', returnReason: '' })
const chapters = computed(() => detail.value.content?.chapters || [])
const activeChapter = computed(() => chapters.value.find((item) => String(item.id) === String(activeChapterId.value)) || chapters.value[0] || null)
const activeAnnotations = computed(() => (detail.value.annotations || []).filter((item) =>
  String(item.chapterId) === String(activeChapter.value?.id)
  && item.snapshotVersion === detail.value.snapshot?.version))

function clearSelection() {
  annotation.rangeStart = null
  annotation.rangeEnd = null
  annotation.selectedText = ''
}

function selectChapter(id) {
  activeChapterId.value = id
  annotation.chapterId = String(id)
  clearSelection()
}

function captureSelection(anchor) {
  annotation.chapterId = String(activeChapter.value?.id || '')
  Object.assign(annotation, anchor)
}

async function load() {
  loading.value = true
  try {
    detail.value = await api.paperReviewDetail(paperId)
    activeChapterId.value = chapters.value[0]?.id || null
    annotation.chapterId = activeChapterId.value ? String(activeChapterId.value) : ''
  } catch (error) { ElMessage.error(error.message || '批阅详情加载失败') }
  finally { loading.value = false }
}

async function addAnnotation() {
  if (!annotation.chapterId || !annotation.content.trim()) return ElMessage.warning('请选择章节并填写批注意见')
  if (annotation.rangeStart === null || !annotation.selectedText) return ElMessage.warning('请先在快照正文中选择要批注的文字')
  try {
    await api.createAnnotation({ paperId, chapterId: String(annotation.chapterId), rangeStart: annotation.rangeStart, rangeEnd: annotation.rangeEnd, selectedText: annotation.selectedText, content: annotation.content.trim() })
    annotation.content = ''
    clearSelection()
    ElMessage.success('批注已添加')
    await load()
  } catch (error) { ElMessage.error(error.message || '批注失败') }
}

async function submitReview(action) {
  if (action === 'RETURN' && !review.returnReason.trim()) return ElMessage.warning('退回时必须填写修改原因')
  if (action === 'PASS' && (review.score === null || !review.grade)) return ElMessage.warning('通过时必须填写分数和等级')
  try {
    await ElMessageBox.confirm(action === 'RETURN' ? '确认退回给学生修改？' : '确认评分并通过论文？', '确认批阅结果', { type: 'warning' })
    await api.reviewPaper({
      paperId, action,
      comment: review.comment || null,
      returnReason: action === 'RETURN' ? review.returnReason : null,
      score: action === 'PASS' ? review.score : null,
      grade: action === 'PASS' ? review.grade : null,
    })
    ElMessage.success(action === 'RETURN' ? '论文已退回' : '论文已通过')
    router.push('/reviews/pending')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message || '批阅提交失败')
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <header class="page-head review-head">
      <div><p class="page-kicker">TEACHER REVIEW</p><h1 class="page-title">{{ detail.paper?.title || '课程论文批阅' }}</h1><p class="page-desc">学生 ID：{{ detail.paper?.studentId }} · 当前快照 v{{ detail.snapshot?.version || '-' }}</p></div>
      <el-button @click="router.push(`/papers/${paperId}/history`)">查看历史</el-button>
    </header>
    <el-alert title="当前展示提交时的不可变快照，批注和评分不会修改学生正文。" type="info" show-icon :closable="false" />
    <div class="review-grid">
      <aside class="panel chapter-panel"><h3>快照章节</h3><button v-for="chapter in chapters" :key="chapter.id" :class="{ active: String(chapter.id) === String(activeChapterId) }" @click="selectChapter(chapter.id)">{{ chapter.title }}</button></aside>
      <main class="panel snapshot-panel">
        <template v-if="activeChapter"><h2>{{ activeChapter.title }}</h2><SnapshotAnnotator :content="activeChapter.content || ''" :annotations="activeAnnotations" @select="captureSelection" /><div v-if="activeChapter.resources?.length" class="attachments"><strong>章节图片：</strong><figure v-for="item in activeChapter.resources" :key="item.id"><img v-if="item.contentBase64" :src="`data:${item.mimeType};base64,${item.contentBase64}`" :alt="item.originalName" /><figcaption>{{ item.originalName }}</figcaption></figure></div></template>
        <el-empty v-else description="快照无章节" />
        <section v-if="detail.content?.references?.length" class="snapshot-references"><h3>参考文献</h3><ol><li v-for="item in detail.content.references" :key="item.id">{{ item.authors }}. {{ item.title }}. {{ item.source }} {{ item.publicationYear }}</li></ol></section>
      </main>
      <aside class="panel action-panel">
        <h3>章节批注</h3>
        <el-alert v-if="annotation.selectedText" :title="`已选择：${annotation.selectedText}`" type="success" :closable="false" />
        <p v-else class="selection-hint">请在左侧快照正文中拖选文字。</p>
        <el-input v-model="annotation.content" type="textarea" :rows="3" placeholder="输入本章节批注意见" />
        <el-button type="primary" plain @click="addAnnotation">添加批注</el-button>
        <div v-if="detail.annotations?.length" class="annotation-list"><article v-for="item in detail.annotations" :key="item.id"><strong>{{ chapters.find(c => String(c.id) === String(item.chapterId))?.title || `章节 ${item.chapterId}` }}</strong><blockquote v-if="item.selectedText">“{{ item.selectedText }}”</blockquote><small v-else>章节级意见</small><p>{{ item.content }}</p></article></div>
        <el-divider />
        <h3>批阅结论</h3>
        <el-input-number v-model="review.score" :min="0" :max="100" placeholder="分数" style="width:100%" />
        <el-select v-model="review.grade" placeholder="评审等级" style="width:100%"><el-option label="优秀" value="EXCELLENT" /><el-option label="良好" value="GOOD" /><el-option label="中等" value="MEDIUM" /><el-option label="及格" value="PASS" /><el-option label="不及格" value="FAIL" /></el-select>
        <el-input v-model="review.comment" type="textarea" :rows="2" placeholder="总体评语（可选）" />
        <el-input v-model="review.returnReason" type="textarea" :rows="2" placeholder="退回修改原因" />
        <div class="review-actions"><el-button type="danger" plain @click="submitReview('RETURN')">退回修改</el-button><el-button type="primary" @click="submitReview('PASS')">评分并通过</el-button></div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.review-head{display:flex;justify-content:space-between;align-items:flex-start}.review-grid{display:grid;grid-template-columns:190px minmax(0,1fr) 330px;gap:16px;margin-top:18px;align-items:start}.chapter-panel,.action-panel{padding:16px;position:sticky;top:16px}.chapter-panel h3,.action-panel h3{margin:0 0 12px;font-family:"Noto Serif SC",serif}.chapter-panel button{display:block;width:100%;border:0;border-radius:6px;padding:9px;text-align:left;background:transparent;cursor:pointer}.chapter-panel button.active{color:var(--brand);font-weight:600;background:var(--paper-deep)}.snapshot-panel{min-height:560px;padding:32px}.snapshot-panel h2{font-family:"Noto Serif SC",serif}.chapter-content{white-space:pre-wrap;font:16px/1.9 "Noto Serif SC","Songti SC",serif}.attachments{display:flex;gap:12px;flex-wrap:wrap;margin-top:24px;padding-top:16px;border-top:1px solid var(--line);font-size:13px}.attachments strong{width:100%}.attachments figure{margin:0}.attachments img{display:block;max-width:240px;max-height:180px;object-fit:contain;border:1px solid var(--line);border-radius:6px}.attachments figcaption{margin-top:5px;color:var(--muted)}.action-panel{display:grid;gap:10px}.annotation-list{max-height:180px;overflow:auto}.annotation-list article{padding:9px;border-left:3px solid var(--brand);background:var(--paper);margin-top:8px}.annotation-list p{margin:4px 0 0;font-size:13px}.review-actions{display:flex;justify-content:flex-end}@media(max-width:1100px){.review-grid{grid-template-columns:180px 1fr}.action-panel{grid-column:1/-1;position:static}}@media(max-width:760px){.review-grid{grid-template-columns:1fr}.chapter-panel{position:static}}
.snapshot-references{margin-top:36px;padding-top:22px;border-top:1px solid var(--line)}.snapshot-references li{margin:8px 0;line-height:1.6}.selection-hint{margin:0;color:var(--muted);font-size:13px}.annotation-list blockquote{margin:6px 0;padding:6px 8px;background:#fff8dc;color:#755b12;font-size:12px}.annotation-list small{color:var(--muted)}
</style>

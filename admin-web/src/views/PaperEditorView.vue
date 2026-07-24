<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/client'
import RichChapterEditor from '../components/editor/RichChapterEditor.vue'
import { createChapterSaver } from '../composables/chapterSave'
import {
  canEditPaper,
  canSubmitPaper,
  coursePaperIssues,
  graduationMetadataIssues,
  isFormalCoursePaper,
  isGeneratedSection,
  normalizeCourseMetadata,
  PAPER_STATUS_LABELS,
  PAPER_TYPE_LABELS,
  paperTypeOf,
} from '../composables/paperRules'

const route = useRoute()
const router = useRouter()
const paperId = Number(route.params.id)
const loading = ref(false)
const paper = ref({})
const teachers = ref([])
const persistedTeacherId = ref(null)
const teacherSaving = ref(false)
const chapters = ref([])
const references = ref([])
const annotations = ref([])
const feedback = ref({ annotations: [], reviews: [] })
const activeId = ref(null)
const saveStatus = ref('idle')
const saveError = ref('')
const imageUrls = reactive({})
const editorReady = ref(false)
const richEditor = ref(null)
const refVisible = ref(false)
const refSaving = ref(false)
const refForm = reactive({
  id: null, referenceType: 'J', authors: '', title: '', source: '', publicationYear: null,
  volume: '', issueNo: '', pages: '', doi: '', publisher: '', publicationPlace: '', url: '', accessedDate: '',
})

const activeChapter = computed(() => chapters.value.find((item) => item.id === activeId.value) || null)
const editable = computed(() => canEditPaper(paper.value))
const submitVisible = computed(() => canSubmitPaper(paper.value))
const activeChapterEditable = computed(() => editable.value
  && activeChapter.value?.editable !== false
  && activeChapter.value?.editableFlag !== false)
const generatedSection = computed(() => isGeneratedSection(activeChapter.value || {}, paper.value))
const graduation = computed(() => paperTypeOf(paper.value) === 'graduation')
const course = computed(() => paperTypeOf(paper.value) === 'course')
const formalCourse = computed(() => isFormalCoursePaper(paper.value))
const formalCourseIssues = computed(() => coursePaperIssues(paper.value, chapters.value))
const formalSummarySection = computed(() => formalCourse.value && [
  'summary_methods', 'summary_best_performance', 'summary_word_count', 'summary_code_lines',
].includes(activeChapter.value?.sectionKey))
const formalCourseBodySection = computed(() => formalCourse.value
  && activeChapter.value?.sectionKey === 'report_body')

const saver = createChapterSaver(async ({ chapterId, contentJson, lockVersion }) => {
  saveStatus.value = 'saving'
  saveError.value = ''
  try {
    const updated = await api.updateChapter(paperId, chapterId, { contentJson, lockVersion })
    const chapter = chapters.value.find((item) => item.id === chapterId)
    if (chapter) {
      chapter.lockVersion = updated.lockVersion
      chapter.content = updated.content
      chapter.contentJson = updated.contentJson
    }
    saveStatus.value = 'saved'
    return updated
  } catch (error) {
    saveStatus.value = error.status === 409 ? 'conflict' : 'error'
    saveError.value = error.message || '保存失败'
    throw error
  }
}, 900)

function scheduleSave() {
  if (!activeChapterEditable.value || !activeChapter.value) return
  saveStatus.value = 'waiting'
  saver.schedule({
    chapterId: activeChapter.value.id,
    contentJson: activeChapter.value.contentJson || '',
    lockVersion: activeChapter.value.lockVersion,
  })
}

async function saveChapter() {
  if (!activeChapterEditable.value || !activeChapter.value) return
  await saver.saveNow({
    chapterId: activeChapter.value.id,
    contentJson: activeChapter.value.contentJson || '',
    lockVersion: activeChapter.value.lockVersion,
  })
  if (saveStatus.value === 'saved') ElMessage.success('章节已保存')
}

async function flushPendingChapter() {
  if (!editable.value || !activeChapter.value) return true
  await saver.flush()
  const ok = !['conflict', 'error'].includes(saveStatus.value)
  if (!ok) ElMessage.error(saveError.value || '当前章节尚未保存，已取消后续操作')
  return ok
}

async function load() {
  loading.value = true
  editorReady.value = false
  saver.cancel()
  try {
    const data = await api.getPaper(paperId)
    paper.value = data.paper || {}
    persistedTeacherId.value = paper.value.teacherId || null
    chapters.value = data.chapters || []
    references.value = data.references || []
    teachers.value = await api.listPaperTeachers().catch(() => [])
    annotations.value = await api.listAnnotations(paperId).catch(() => [])
    feedback.value = paper.value.status !== 'draft'
      ? await api.paperReviewDetail(paperId).catch(() => ({ annotations: [], reviews: [] }))
      : { annotations: [], reviews: [] }
    if (!chapters.value.some((item) => item.id === activeId.value)) activeId.value = chapters.value[0]?.id || null
    saveStatus.value = 'idle'
    saveError.value = ''
    await loadImages()
    editorReady.value = true
    await nextTick()
  } catch (error) { ElMessage.error(error.message || '论文加载失败') }
  finally { loading.value = false }
}

async function selectChapter(chapterId) {
  if (chapterId !== activeId.value && await flushPendingChapter()) activeId.value = chapterId
}

async function saveTitle() {
  if (!editable.value) return
  try {
    const updated = await api.updatePaper(paperId, { title: paper.value.title, lockVersion: paper.value.lockVersion })
    paper.value = { ...paper.value, ...updated }
    ElMessage.success('题目已保存')
  } catch (error) {
    if (error.status === 409) ElMessage.warning('题目已被更新，请刷新后重试')
    else ElMessage.error(error.message || '题目保存失败')
  }
}

async function saveMetadata({ silent = false } = {}) {
  if (!editable.value) return false
  let metadata
  if (graduation.value) {
    const issues = graduationMetadataIssues(paper.value)
    if (issues.length) {
      ElMessage.warning(`请补充：${issues.join('、')}`)
      return false
    }
    metadata = {
      titleEn: paper.value.titleEn || '', majorName: paper.value.majorName || '',
      studentNumber: paper.value.studentNumber || '', gradeName: paper.value.gradeName || '',
      workType: paper.value.workType || 'THESIS', completionYear: paper.value.completionYear,
      completionMonth: paper.value.completionMonth, teacherId: paper.value.teacherId || undefined,
    }
  } else if (course.value) {
    metadata = normalizeCourseMetadata(paper.value)
  } else {
    return false
  }
  try {
    const updated = await api.updatePaper(paperId, {
      title: paper.value.title, lockVersion: paper.value.lockVersion,
      ...metadata,
    })
    paper.value = { ...paper.value, ...updated }
    if (!silent) ElMessage.success('论文与封面信息已保存')
    return true
  } catch (error) {
    ElMessage.error(error.message || '论文信息保存失败')
    return false
  }
}

function validateFormalCourse() {
  if (!formalCourse.value || !formalCourseIssues.value.length) return true
  ElMessage.warning(`正式导出或提交前请补充：${formalCourseIssues.value.join('、')}`)
  return false
}

async function saveTeacher({ silent = false } = {}) {
  if (!editable.value) return false
  if (!paper.value.teacherId) {
    ElMessage.warning('提交前必须选择指导或批阅教师')
    return false
  }
  teacherSaving.value = true
  try {
    const updated = await api.updatePaper(paperId, {
      title: paper.value.title,
      lockVersion: paper.value.lockVersion,
      teacherId: Number(paper.value.teacherId),
    })
    paper.value = { ...paper.value, ...updated }
    persistedTeacherId.value = paper.value.teacherId
    if (!silent) ElMessage.success('教师已保存')
    return true
  } catch (error) {
    if (error.status === 409) ElMessage.warning('论文信息已被更新，请刷新后重试')
    else ElMessage.error(error.message || '教师保存失败')
    return false
  } finally {
    teacherSaving.value = false
  }
}

async function loadImages() {
  Object.values(imageUrls).forEach((url) => URL.revokeObjectURL(url))
  Object.keys(imageUrls).forEach((key) => delete imageUrls[key])
  const resources = chapters.value.flatMap((chapter) => chapter.resources || [])
  await Promise.all(resources.map(async (resource) => {
    try { imageUrls[resource.id] = URL.createObjectURL(await api.resourceContent(resource.id)) }
    catch { /* 文件名仍可见，避免单张损坏阻断编辑 */ }
  }))
}

async function uploadImage(uploadFile) {
  const file = uploadFile.raw
  if (!file || !activeChapter.value) return
  if (!['image/png', 'image/jpeg'].includes(file.type)) return ElMessage.warning('仅支持 PNG/JPEG 图片')
  if (file.size > 5 * 1024 * 1024) return ElMessage.warning('图片不能超过 5 MiB')
  if (!await flushPendingChapter()) return
  try {
    const resource = await api.uploadImage(paperId, activeChapter.value.id, file)
    activeChapter.value.resources = [...(activeChapter.value.resources || []), resource]
    try { imageUrls[resource.id] = URL.createObjectURL(await api.resourceContent(resource.id)) }
    catch { /* 编辑器会显示可定位的图片占位符 */ }
    richEditor.value?.insertImage(resource)
    ElMessage.success('图片已上传')
  } catch (error) { ElMessage.error(error.message || '上传失败') }
}

async function removeImage(resource) {
  if (!await flushPendingChapter()) return
  try {
    await api.deleteResource(resource.id)
    ElMessage.success('图片已删除')
    await load()
  } catch (error) { ElMessage.error(error.message || '删除失败') }
}

function openReference(item) {
  Object.assign(refForm, item || {
    id: null, referenceType: 'J', authors: '', title: '', source: '', publicationYear: null,
    volume: '', issueNo: '', pages: '', doi: '', publisher: '', publicationPlace: '', url: '', accessedDate: '',
  })
  refVisible.value = true
}

async function saveReference() {
  if (!refForm.authors.trim() || !refForm.title.trim()) return ElMessage.warning('作者和文献标题不能为空')
  refSaving.value = true
  const payload = {
    referenceType: refForm.referenceType, authors: refForm.authors.trim(), title: refForm.title.trim(), source: refForm.source || null,
    publicationYear: refForm.publicationYear || null, volume: refForm.volume || null,
    issueNo: refForm.issueNo || null, pages: refForm.pages || null, doi: refForm.doi || null,
    publisher: refForm.publisher || null, publicationPlace: refForm.publicationPlace || null,
    url: refForm.url || null, accessedDate: refForm.accessedDate || null,
  }
  try {
    if (refForm.id) await api.updateReference(paperId, refForm.id, payload)
    else await api.createReference(paperId, payload)
    refVisible.value = false
    references.value = await api.listReferences(paperId)
    ElMessage.success('参考文献已保存')
  } catch (error) { ElMessage.error(error.message || '保存失败') }
  finally { refSaving.value = false }
}

async function deleteReference(item) {
  try {
    await api.deleteReference(paperId, item.id)
    references.value = await api.listReferences(paperId)
  } catch (error) { ElMessage.error(error.message || '删除失败') }
}

async function moveReference(index, offset) {
  const next = index + offset
  if (next < 0 || next >= references.value.length) return
  const reordered = [...references.value]
  ;[reordered[index], reordered[next]] = [reordered[next], reordered[index]]
  try { references.value = await api.reorderReferences(paperId, reordered.map((item) => item.id)) }
  catch (error) { ElMessage.error(error.message || '排序失败') }
}

async function exportPaper(format) {
  try {
    if (!await flushPendingChapter()) return
    if (!validateFormalCourse()) return
    if (formalCourse.value && editable.value && !await saveMetadata({ silent: true })) return
    const { blob, filename } = format === 'pdf' ? await api.exportPdf(paperId) : await api.exportDocx(paperId)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename || `${paper.value.title || '论文'}.${format}`
    link.click()
    URL.revokeObjectURL(url)
  } catch (error) { ElMessage.error(error.message || '导出失败') }
}

async function openPreview() {
  if (await flushPendingChapter()) router.push(`/papers/${paperId}/preview`)
}

async function submit() {
  try {
    if (!await flushPendingChapter()) return
    if (!validateFormalCourse()) return
    if (formalCourse.value && editable.value && !await saveMetadata({ silent: true })) return
    if (!paper.value.teacherId) return ElMessage.warning('请先选择指导或批阅教师')
    if (String(paper.value.teacherId) !== String(persistedTeacherId.value)
      && !await saveTeacher({ silent: true })) return
    await ElMessageBox.confirm('提交后论文将锁定，确认提交给教师批阅？', '提交论文', { type: 'warning' })
    await api.submitPaper(paperId)
    ElMessage.success('已提交，等待教师批阅')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message || '提交失败')
  }
}

onMounted(load)
onBeforeRouteLeave(async () => await flushPendingChapter())
onBeforeUnmount(() => {
  saver.cancel()
  Object.values(imageUrls).forEach((url) => URL.revokeObjectURL(url))
})
</script>

<template>
  <div v-loading="loading">
    <header class="editor-head">
      <div>
        <p class="page-kicker">PAPER WORKSPACE</p>
        <div class="title-line">
          <el-input v-model="paper.title" class="title-input" :readonly="!editable" @keyup.enter="saveTitle" />
          <el-button v-if="editable" plain @click="saveTitle">保存题目</el-button>
        </div>
        <div class="meta-line">
          <el-tag effect="plain">{{ PAPER_TYPE_LABELS[paperTypeOf(paper)] || paperTypeOf(paper) }}</el-tag>
          <el-tag :type="paper.status === 'returned' ? 'warning' : paper.status === 'completed' ? 'success' : 'info'" effect="plain">{{ PAPER_STATUS_LABELS[paper.status] || paper.status }}</el-tag>
          <span>模板版本 v{{ paper.templateVersion }}</span>
        </div>
        <div v-if="editable" class="teacher-line">
          <span>指导/批阅教师</span>
          <el-select v-model="paper.teacherId" filterable clearable placeholder="提交前必须选择" style="width:220px">
            <el-option v-for="teacher in teachers" :key="teacher.id" :value="teacher.id" :label="teacher.name" />
          </el-select>
          <el-button plain :loading="teacherSaving" @click="saveTeacher()">保存教师</el-button>
        </div>
        <div v-else-if="paper.teacherId" class="teacher-line">
          <span>指导/批阅教师：{{ teachers.find(item => Number(item.id) === Number(paper.teacherId))?.name || `ID ${paper.teacherId}` }}</span>
        </div>
      </div>
      <div class="head-actions">
        <el-button @click="router.push(`/papers/${paperId}/history`)">历史记录</el-button>
        <el-button @click="openPreview">整篇预览</el-button>
        <el-button @click="exportPaper('docx')">导出 DOCX</el-button>
        <el-button @click="exportPaper('pdf')">导出 PDF</el-button>
        <el-button v-if="submitVisible" type="primary" @click="submit">提交批阅</el-button>
      </div>
    </header>

    <el-alert v-if="!editable" title="论文当前为只读状态；教师退回后可继续修改。" type="info" :closable="false" show-icon />
    <section v-if="graduation" class="panel thesis-meta-panel">
      <div class="section-head"><div><h2>封面与论文信息</h2><span>用于正式封面，不会混入正文</span></div><el-button v-if="editable" type="primary" plain @click="saveMetadata">保存论文信息</el-button></div>
      <div class="thesis-meta-grid">
        <el-form-item label="英文题目"><el-input v-model="paper.titleEn" :readonly="!editable" /></el-form-item>
        <el-form-item label="专业"><el-input v-model="paper.majorName" :readonly="!editable" /></el-form-item>
        <el-form-item label="学号"><el-input v-model="paper.studentNumber" :readonly="!editable" /></el-form-item>
        <el-form-item label="年级"><el-input v-model="paper.gradeName" :readonly="!editable" /></el-form-item>
        <el-form-item label="成果类型"><el-select v-model="paper.workType" :disabled="!editable"><el-option value="THESIS" label="本科毕业论文" /><el-option value="DESIGN" label="本科毕业设计" /></el-select></el-form-item>
        <el-form-item label="完成年月"><div class="date-fields"><el-input-number v-model="paper.completionYear" :disabled="!editable" :min="2000" :max="9999" /><el-input-number v-model="paper.completionMonth" :disabled="!editable" :min="1" :max="12" /></div></el-form-item>
      </div>
    </section>
    <section v-if="course" class="panel thesis-meta-panel">
      <div class="section-head">
        <div><h2>课程论文封面信息</h2><span>学生姓名与学院来自账号资料；正式模板导出和提交前必须完整</span></div>
        <el-button v-if="editable" type="primary" plain @click="saveMetadata">保存课程信息</el-button>
      </div>
      <div class="thesis-meta-grid">
        <el-form-item label="学生姓名"><el-input :model-value="paper.studentName || ''" readonly /></el-form-item>
        <el-form-item label="学院"><el-input :model-value="paper.collegeName || ''" readonly /></el-form-item>
        <el-form-item label="课程名称" :required="formalCourse"><el-input v-model="paper.courseName" :readonly="!editable" maxlength="200" /></el-form-item>
        <el-form-item label="学号" :required="formalCourse"><el-input v-model="paper.studentNumber" :readonly="!editable" /></el-form-item>
        <el-form-item label="年级" :required="formalCourse"><el-input v-model="paper.gradeName" :readonly="!editable" /></el-form-item>
        <el-form-item label="专业" :required="formalCourse"><el-input v-model="paper.majorName" :readonly="!editable" /></el-form-item>
        <el-form-item label="学年" :required="formalCourse"><el-input v-model="paper.academicYear" :readonly="!editable" maxlength="32" /></el-form-item>
        <el-form-item label="学期" :required="formalCourse"><el-input v-model="paper.semester" :readonly="!editable" maxlength="16" /></el-form-item>
      </div>
    </section>
    <el-alert
      v-if="formalCourse && formalCourseIssues.length"
      :title="`正式导出/提交前请补充或修正：${formalCourseIssues.join('、')}`"
      type="warning"
      :closable="false"
      show-icon
      class="save-alert"
    />
    <section v-if="feedback.annotations?.length || feedback.reviews?.length" class="panel feedback-panel">
      <div class="section-head"><h3>教师意见</h3><el-button link @click="router.push(`/papers/${paperId}/history`)">查看完整历史</el-button></div>
      <p v-for="item in feedback.reviews" :key="`review-${item.id}`"><strong>{{ item.action === 'RETURN' ? '退回原因' : '批阅结论' }}：</strong>{{ item.returnReason || item.comment || item.summary || `${item.score ?? '-'} 分，${item.grade || '-'}` }}</p>
      <p v-for="item in feedback.annotations" :key="`annotation-${item.id}`"><strong>章节批注：</strong><span v-if="item.selectedText">“{{ item.selectedText }}” — </span>{{ item.content }}</p>
    </section>
    <el-alert v-if="saveStatus === 'conflict'" :title="saveError || '章节已被其他请求更新'" type="error" :closable="false" show-icon class="save-alert">
      <template #default><el-button size="small" @click="load">刷新获取最新内容</el-button></template>
    </el-alert>

    <div class="editor-grid">
      <aside class="chapter-panel panel">
        <h3>章节目录</h3>
        <button v-for="chapter in chapters" :key="chapter.id" class="chapter-item" :class="{ active: chapter.id === activeId }" :style="{ paddingLeft: `${12 + (chapter.levelNo - 1) * 16}px` }" @click="selectChapter(chapter.id)">
          {{ chapter.title }}
        </button>
      </aside>

      <main v-if="activeChapter" class="writing-panel panel">
        <div class="writing-head">
          <div><span class="chapter-no">章节</span><h2>{{ activeChapter.title }}</h2></div>
          <div class="save-state">
            <span v-if="saveStatus === 'waiting'">等待自动保存</span>
            <span v-else-if="saveStatus === 'saving'">正在保存…</span>
            <span v-else-if="saveStatus === 'saved'">已保存</span>
            <span v-else-if="saveStatus === 'error'" class="error">{{ saveError }}</span>
            <el-button v-if="editable" size="small" type="primary" plain @click="saveChapter">立即保存</el-button>
          </div>
        </div>
        <el-alert v-if="generatedSection" title="该页面由系统根据论文信息和正文自动生成，可在整篇预览中查看。" type="info" :closable="false" class="chapter-readonly-alert" />
        <el-alert v-else-if="editable && !activeChapterEditable" title="该章节由模板固定，不能修改正文。" type="info" :closable="false" class="chapter-readonly-alert" />
        <el-alert v-else-if="formalSummarySection" title="报告摘要仅支持文字、换行与文献引用，不支持列表、图片或表格。" type="info" :closable="false" class="chapter-readonly-alert" />
        <el-alert v-else-if="formalCourseBodySection" title="标题名称、标题数量与正文内容均由学生自行确定；请使用工具栏中的一级标题、二级标题、三级标题设置对应格式。" type="info" :closable="false" class="chapter-readonly-alert" />
        <RichChapterEditor
          v-if="editorReady && !generatedSection"
          ref="richEditor"
          :key="activeChapter.id"
          v-model="activeChapter.contentJson"
          :legacy-content="activeChapter.content || ''"
          :editable="activeChapterEditable"
          :text-only="formalSummarySection"
          :references="references"
          :resource-urls="imageUrls"
          @change="scheduleSave"
        />

        <section v-if="!generatedSection && !formalSummarySection" class="asset-section">
          <div class="section-head"><h3>章节图片</h3><span>PNG/JPEG，最大 5 MiB；导出时紧随正文</span></div>
          <div v-if="activeChapter.resources?.length" class="image-grid">
            <figure v-for="resource in activeChapter.resources" :key="resource.id">
              <img v-if="imageUrls[resource.id]" :src="imageUrls[resource.id]" :alt="resource.originalName" />
              <figcaption>{{ resource.originalName }}</figcaption>
              <el-button v-if="editable" link type="danger" @click="removeImage(resource)">删除</el-button>
            </figure>
          </div>
          <el-empty v-else :image-size="56" description="本章节暂无图片" />
          <el-upload v-if="editable" :auto-upload="false" :show-file-list="false" accept="image/png,image/jpeg" :on-change="uploadImage">
            <el-button>上传图片</el-button>
          </el-upload>
        </section>
      </main>
    </div>

    <section v-if="annotations.length" class="panel feedback-panel">
      <div class="section-head"><div><h2>教师批注</h2><span>修改后可重新提交论文</span></div></div>
      <article v-for="item in annotations" :key="item.id" class="feedback-item">
        <strong>{{ chapters.find(chapter => String(chapter.id) === String(item.chapterId))?.title || `章节 ${item.chapterId}` }}</strong>
        <p>{{ item.content }}</p>
        <small v-if="item.replyContent">学生回复：{{ item.replyContent }}</small>
      </article>
    </section>

    <section class="panel reference-panel">
      <div class="section-head"><div><h2>参考文献</h2><span>按文末出现顺序排列</span></div><el-button v-if="editable" type="primary" plain @click="openReference()">添加文献</el-button></div>
      <el-table :data="references" empty-text="暂无参考文献">
        <el-table-column type="index" label="#" width="55" />
        <el-table-column prop="authors" label="作者" width="160" />
        <el-table-column prop="referenceType" label="类型" width="90" />
        <el-table-column prop="title" label="题名" min-width="220" />
        <el-table-column prop="source" label="来源" min-width="130" />
        <el-table-column prop="publicationYear" label="年份" width="80" />
        <el-table-column v-if="editable" label="操作" width="220">
          <template #default="{ row, $index }">
            <el-button link @click="moveReference($index, -1)">上移</el-button><el-button link @click="moveReference($index, 1)">下移</el-button><el-button link type="primary" @click="openReference(row)">编辑</el-button><el-button link type="danger" @click="deleteReference(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="refVisible" :title="refForm.id ? '编辑参考文献' : '添加参考文献'" width="620px">
      <el-form label-position="top">
        <el-form-item label="文献类型" required>
          <el-select v-model="refForm.referenceType" style="width:100%">
            <el-option v-for="type in ['J','M','A_C','D','R','P','S','N','DB_OL','DB_MT','M_CD','CP_DK','J_OL','EB_OL']" :key="type" :value="type" :label="type.replace('_','/')" />
          </el-select>
        </el-form-item>
        <div class="form-cols"><el-form-item label="作者" required><el-input v-model="refForm.authors" /></el-form-item><el-form-item label="年份"><el-input-number v-model="refForm.publicationYear" :min="1000" :max="9999" /></el-form-item></div>
        <el-form-item label="文献题名" required><el-input v-model="refForm.title" /></el-form-item>
        <el-form-item label="来源/期刊"><el-input v-model="refForm.source" /></el-form-item>
        <div class="form-cols three"><el-form-item label="卷"><el-input v-model="refForm.volume" /></el-form-item><el-form-item label="期"><el-input v-model="refForm.issueNo" /></el-form-item><el-form-item label="页码"><el-input v-model="refForm.pages" /></el-form-item></div>
        <el-form-item label="DOI"><el-input v-model="refForm.doi" /></el-form-item>
        <div class="form-cols"><el-form-item label="出版地"><el-input v-model="refForm.publicationPlace" /></el-form-item><el-form-item label="出版社"><el-input v-model="refForm.publisher" /></el-form-item></div>
        <el-form-item label="在线地址"><el-input v-model="refForm.url" /></el-form-item>
        <el-form-item label="引用日期"><el-input v-model="refForm.accessedDate" placeholder="YYYY-MM-DD" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="refVisible = false">取消</el-button><el-button type="primary" :loading="refSaving" @click="saveReference">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.editor-head { display:flex; justify-content:space-between; gap:20px; align-items:flex-start; margin-bottom:18px; padding-bottom:16px; border-bottom:1px solid var(--line); }
.title-line { display:flex; gap:10px; align-items:center; }
.title-input { width:min(620px, 58vw); }
.title-input :deep(.el-input__wrapper) { box-shadow:none; border-bottom:1px solid var(--line); border-radius:0; background:transparent; }
.title-input :deep(.el-input__inner) { font:600 26px "Noto Serif SC",serif; color:var(--ink); }
.meta-line,.teacher-line,.head-actions,.save-state,.section-head { display:flex; gap:10px; align-items:center; }
.meta-line { margin-top:10px; color:var(--muted); font-size:13px; }
.teacher-line { margin-top:12px; color:var(--muted); font-size:13px; }
.save-alert { margin:12px 0; }
.feedback-panel { margin:14px 0; padding:16px 20px; }.feedback-panel p { margin:8px 0; color:var(--ink-soft); }
.thesis-meta-panel { margin:14px 0; padding:20px; }
.thesis-meta-grid { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:8px 18px; }
.date-fields { display:flex; gap:8px; }
.editor-grid { display:grid; grid-template-columns:240px minmax(0,1fr); gap:18px; margin-top:18px; align-items:start; }
.chapter-panel { padding:14px; position:sticky; top:18px; }
.chapter-panel h3 { margin:4px 10px 12px; font:600 16px "Noto Serif SC",serif; }
.chapter-item { width:100%; border:0; padding:10px 12px; text-align:left; border-radius:6px; color:var(--ink-soft); background:transparent; cursor:pointer; }
.chapter-item:hover,.chapter-item.active { color:var(--brand); background:var(--paper-deep); font-weight:600; }
.writing-panel { padding:26px; }
.writing-head { display:flex; justify-content:space-between; gap:16px; align-items:flex-end; margin-bottom:16px; }
.writing-head h2 { margin:4px 0 0; font:600 22px "Noto Serif SC",serif; }
.chapter-no,.section-head span,.save-state { color:var(--muted); font-size:12px; }
.save-state .error { color:var(--seal); }
.chapter-readonly-alert { margin-bottom:12px; }
.asset-section { margin-top:28px; padding-top:20px; border-top:1px solid var(--line); }
.section-head { justify-content:space-between; margin-bottom:14px; }
.section-head h2,.section-head h3 { margin:0; font-family:"Noto Serif SC",serif; }
.image-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(150px,1fr)); gap:14px; margin-bottom:14px; }
figure { margin:0; padding:10px; border:1px solid var(--line); border-radius:8px; background:#fff; }
figure img { width:100%; height:120px; object-fit:contain; background:var(--paper); }
figcaption { margin-top:6px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; font-size:12px; }
.reference-panel { margin-top:18px; }
.feedback-panel { margin-top:18px; }
.feedback-item { margin-top:10px; padding:12px 14px; border-left:3px solid var(--seal); background:var(--paper); }
.feedback-item p { margin:6px 0; white-space:pre-wrap; }
.feedback-item small { color:var(--muted); }
.form-cols { display:grid; grid-template-columns:2fr 1fr; gap:16px; }.form-cols.three { grid-template-columns:repeat(3,1fr); }
@media(max-width:900px){.editor-grid{grid-template-columns:1fr}.chapter-panel{position:static}.editor-head{flex-direction:column}.title-input{width:100%}.form-cols,.form-cols.three,.thesis-meta-grid{grid-template-columns:1fr}}
</style>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api, currentUser } from '../api/client'
import {
  courseCreateMetadataIssues,
  isFormalCourseTemplate,
  normalizeCourseMetadata,
  PAPER_TYPE_LABELS,
} from '../composables/paperRules'

const router = useRouter()
const templates = ref([])
const teachers = ref([])
const loading = ref(false)
const user = currentUser()
const colleges = ref([])
const filters = reactive({ collegeId: user?.collegeId || '', paperType: '' })
const now = new Date()
const form = reactive({
  title: '', titleEn: '', templateId: '', teacherId: '', majorName: '', studentNumber: '',
  gradeName: '', workType: 'THESIS', completionYear: now.getFullYear(), completionMonth: now.getMonth() + 1,
  courseName: '', academicYear: '', semester: '',
})
const selectedTemplate = computed(() => templates.value.find((item) => item.id === form.templateId))
const selectedType = computed(() => selectedTemplate.value?.paperType || '')
const formalCourseTemplate = computed(() => isFormalCourseTemplate(selectedTemplate.value || {}))

async function loadOptions() {
  try {
    const [templateData, teacherData, collegeData] = await Promise.all([
      api.listTemplates({ collegeId: filters.collegeId, paperType: filters.paperType, status: 'enabled' }),
      api.listPaperTeachers().catch(() => []),
      api.listColleges('enabled').catch(() => []),
    ])
    templates.value = (templateData || []).filter((item) => item.status === 'enabled')
    teachers.value = teacherData || []
    colleges.value = collegeData || []
  } catch (error) { ElMessage.error(error.message || '选项加载失败') }
}

async function changeType() {
  form.templateId = ''
  form.teacherId = ''
  await loadOptions()
}

async function create() {
  if (!form.title.trim()) return ElMessage.warning('请输入论文题目')
  if (!form.templateId) return ElMessage.warning('请选择模板')
  const courseMetadata = normalizeCourseMetadata(form)
  const missing = courseCreateMetadataIssues(selectedTemplate.value || {}, form)
  if (missing.length) return ElMessage.warning(`请补充：${missing.join('、')}`)
  loading.value = true
  try {
    const paper = await api.createPaper({
      title: form.title.trim(),
      templateId: Number(form.templateId),
      teacherId: form.teacherId ? Number(form.teacherId) : undefined,
      ...(selectedType.value === 'graduation' ? {
        titleEn: form.titleEn.trim(), majorName: form.majorName.trim(),
        studentNumber: form.studentNumber.trim(), gradeName: form.gradeName.trim(),
        workType: form.workType, completionYear: form.completionYear, completionMonth: form.completionMonth,
      } : {}),
      ...(selectedType.value === 'course' ? courseMetadata : {}),
    })
    ElMessage.success('论文已创建，章节已按当前模板版本固化')
    router.push(`/papers/${paper.id}`)
  } catch (error) { ElMessage.error(error.message || '创建失败') }
  finally { loading.value = false }
}

onMounted(loadOptions)
</script>

<template>
  <div class="narrow-page">
    <header class="page-head">
      <p class="page-kicker">NEW PAPER</p>
      <h1 class="page-title">创建论文</h1>
      <p class="page-desc">创建后章节结构固定，模板后续升级不会影响当前论文。</p>
    </header>
    <section class="panel form-panel">
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="论文题目" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="请输入题目" />
        </el-form-item>
        <div class="filter-grid">
          <el-form-item label="学院">
            <el-select v-model="filters.collegeId" disabled style="width:100%" placeholder="当前学院">
              <el-option v-for="college in colleges" :key="college.id" :value="college.id" :label="college.name" />
            </el-select>
          </el-form-item>
          <el-form-item label="论文类型">
            <el-select v-model="filters.paperType" clearable style="width:100%" placeholder="全部类型" @change="changeType">
              <el-option v-for="(label, value) in PAPER_TYPE_LABELS" :key="value" :value="value" :label="label" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="论文模板" required>
          <el-select v-model="form.templateId" style="width: 100%" placeholder="选择已启用模板">
            <el-option v-for="item in templates" :key="item.id" :value="item.id" :label="`${item.name} · ${PAPER_TYPE_LABELS[item.paperType] || item.paperType}`" />
          </el-select>
        </el-form-item>
        <el-alert v-if="selectedTemplate" :title="`将创建${PAPER_TYPE_LABELS[selectedType]}，绑定模板版本 v${selectedTemplate.currentVersion || '-'}`" type="info" :closable="false" show-icon />
        <section v-if="selectedType === 'graduation'" class="thesis-fields">
          <h3>毕业论文封面信息</h3>
          <el-form-item label="英文题目"><el-input v-model="form.titleEn" maxlength="300" /></el-form-item>
          <div class="filter-grid">
            <el-form-item label="专业"><el-input v-model="form.majorName" /></el-form-item>
            <el-form-item label="学号"><el-input v-model="form.studentNumber" /></el-form-item>
            <el-form-item label="年级"><el-input v-model="form.gradeName" placeholder="如 2023级" /></el-form-item>
            <el-form-item label="成果类型">
              <el-radio-group v-model="form.workType"><el-radio value="THESIS">毕业论文</el-radio><el-radio value="DESIGN">毕业设计</el-radio></el-radio-group>
            </el-form-item>
            <el-form-item label="完成年份"><el-input-number v-model="form.completionYear" :min="2000" :max="9999" /></el-form-item>
            <el-form-item label="完成月份"><el-input-number v-model="form.completionMonth" :min="1" :max="12" /></el-form-item>
          </div>
        </section>
        <section v-if="selectedType === 'course'" class="thesis-fields">
          <h3>课程论文封面信息</h3>
          <div class="filter-grid">
            <el-form-item label="课程名称" :required="formalCourseTemplate"><el-input v-model="form.courseName" maxlength="200" /></el-form-item>
            <el-form-item label="学号" :required="formalCourseTemplate"><el-input v-model="form.studentNumber" /></el-form-item>
            <el-form-item label="年级" :required="formalCourseTemplate"><el-input v-model="form.gradeName" placeholder="如 2024级" /></el-form-item>
            <el-form-item label="专业" :required="formalCourseTemplate"><el-input v-model="form.majorName" /></el-form-item>
            <el-form-item label="学年" :required="formalCourseTemplate"><el-input v-model="form.academicYear" maxlength="32" placeholder="如 2025-2026" /></el-form-item>
            <el-form-item label="学期" :required="formalCourseTemplate"><el-input v-model="form.semester" maxlength="16" placeholder="如 第二学期" /></el-form-item>
          </div>
          <el-alert
            :title="`学生姓名：${user?.name || '以账号资料为准'}；学院信息将从当前账号自动带入`"
            type="info"
            :closable="false"
          />
        </section>
        <el-form-item v-if="selectedTemplate" label="指导/批阅教师（可稍后选择）" class="teacher-field">
          <el-select v-model="form.teacherId" filterable clearable style="width: 100%" placeholder="创建草稿时可以暂不选择">
            <el-option v-for="teacher in teachers" :key="teacher.id" :value="teacher.id" :label="teacher.name || teacher.username" />
          </el-select>
        </el-form-item>
        <div class="form-actions">
          <el-button @click="router.push('/papers')">取消</el-button>
          <el-button type="primary" :loading="loading" @click="create">创建并进入编辑</el-button>
        </div>
      </el-form>
    </section>
  </div>
</template>

<style scoped>
.narrow-page { max-width: 760px; margin: 0 auto; }
.form-panel { padding: 28px; }
.teacher-field { margin-top: 20px; }
.form-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 28px; }
.filter-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.thesis-fields { margin-top:20px; padding:18px; border:1px solid var(--line); border-radius:8px; background:var(--paper); }
.thesis-fields h3 { margin:0 0 16px; }
@media(max-width:640px){.filter-grid{grid-template-columns:1fr}}
</style>

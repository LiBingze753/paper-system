<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { PAPER_TYPES } from '../data/seed'
import FormatDesigner from '../components/template/FormatDesigner.vue'
import StructureDesigner from '../components/template/StructureDesigner.vue'
import TemplatePreview from '../components/template/TemplatePreview.vue'
import { createDefaultFormat, createDefaultStructure, normalizeTemplateModel, serializeTemplateModel, validateTemplateModel } from '../components/template/templateModel'
import { getTemplate, listColleges, saveTemplate } from '../store/db'

const router = useRouter()
const route = useRoute()
const isEdit = computed(() => Boolean(route.params.id))
const colleges = ref([])
const activeTab = ref('structure')
const advancedOpen = ref([])
const structureJson = ref('')
const formatJson = ref('')
const form = reactive({
  id: null,
  name: '',
  collegeId: null,
  paperType: 'graduation',
  currentVersion: '',
  status: 'enabled',
  structure: [],
  format: createDefaultFormat(),
})
const ready = ref(false)

function setDefaults(type = 'graduation') {
  form.structure = createDefaultStructure(type)
  form.format = createDefaultFormat(type)
  syncJson()
}

function syncJson() {
  structureJson.value = JSON.stringify(form.structure, null, 2)
  formatJson.value = JSON.stringify(form.format, null, 2)
}

function applyJson() {
  try {
    const model = normalizeTemplateModel({ structure: JSON.parse(structureJson.value), format: JSON.parse(formatJson.value) }, form.paperType)
    form.structure = model.structure
    form.format = model.format
    ElMessage.success('高级 JSON 已应用到可视化表单')
  } catch {
    ElMessage.error('章节结构与排版规则必须是合法 JSON')
  }
}

function onTypeChange(type) {
  if (!isEdit.value) setDefaults(type)
}

async function submit() {
  if (!form.name.trim() || !form.collegeId) return ElMessage.warning('请填写模板名称并选择学院')
  const errors = validateTemplateModel(form, form.paperType)
  if (errors.length) return ElMessage.error(errors.slice(0, 3).join('；'))
  const model = serializeTemplateModel(form)
  try {
    await saveTemplate({ ...form, name: form.name.trim(), ...model })
    ElMessage.success(isEdit.value ? '已发布新版本' : '模板已创建')
    router.push('/templates')
  } catch (error) { ElMessage.error(error.message || '保存失败') }
}

onMounted(async () => {
  try {
    colleges.value = (await listColleges()).filter((college) => college.status === 'enabled' || isEdit.value)
    if (isEdit.value) {
      const template = await getTemplate(route.params.id)
      const model = normalizeTemplateModel(template, template.paperType || 'graduation')
      Object.assign(form, {
        id: template.id,
        name: template.name,
        collegeId: template.collegeId,
        paperType: template.paperType,
        currentVersion: template.currentVersion || template.versionNo || '',
        status: template.status,
        structure: model.structure,
        format: model.format,
      })
      syncJson()
    } else {
      form.collegeId = colleges.value[0]?.id || null
      setDefaults('graduation')
    }
  } catch (error) {
    ElMessage.error(error.message || '模板加载失败')
  } finally {
    ready.value = true
  }
})
</script>

<template>
  <div>
    <header class="page-head"><p class="page-kicker">模板设计器</p><h1 class="page-title">{{ isEdit ? '编辑并发布新版本' : '新建论文模板' }}</h1><p class="page-desc">通过可视化表单定义结构与排版；发布后已有论文仍使用原版本。</p></header>
    <el-skeleton v-if="!ready" animated :rows="8" />
    <template v-else>
    <section class="panel base-form">
      <el-form label-position="top">
        <div class="base-grid">
          <el-form-item label="模板名称" required><el-input v-model="form.name" /></el-form-item>
          <el-form-item label="所属学院" required><el-select v-model="form.collegeId"><el-option v-for="college in colleges" :key="college.id" :label="college.name" :value="college.id" /></el-select></el-form-item>
          <el-form-item label="论文类型"><el-select v-model="form.paperType" @change="onTypeChange"><el-option v-for="type in PAPER_TYPES" :key="type.value" :label="type.label" :value="type.value" /></el-select></el-form-item>
          <el-form-item label="状态"><el-select v-model="form.status"><el-option label="启用" value="enabled" /><el-option label="停用" value="disabled" /></el-select></el-form-item>
        </div>
      </el-form>
    </section>
    <section class="panel designer-panel">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="章节结构" name="structure"><StructureDesigner v-model="form.structure" /></el-tab-pane>
        <el-tab-pane label="排版规则" name="format"><FormatDesigner v-model="form.format" :paper-type="form.paperType" /></el-tab-pane>
        <el-tab-pane label="实时预览" name="preview">
          <TemplatePreview
            :title="form.name"
            :paper-type="form.paperType"
            :template-version="form.currentVersion"
            :structure="form.structure"
            :format="form.format"
          />
        </el-tab-pane>
      </el-tabs>
      <el-collapse v-model="advancedOpen" class="advanced-json" @change="syncJson"><el-collapse-item title="高级 JSON（诊断与批量调整）" name="json">
        <el-alert title="可视化表单是默认入口；手工修改后请点击“应用 JSON”。" type="info" :closable="false" />
        <div class="json-grid"><el-input v-model="structureJson" type="textarea" :rows="16" class="mono" /><el-input v-model="formatJson" type="textarea" :rows="16" class="mono" /></div>
        <el-button plain @click="applyJson">应用 JSON</el-button>
      </el-collapse-item></el-collapse>
    </section>
    <div class="submit-bar"><el-button @click="router.push('/templates')">取消</el-button><el-button type="primary" @click="submit">{{ isEdit ? '发布新版本' : '创建模板' }}</el-button></div>
    </template>
  </div>
</template>

<style scoped>
.base-form{margin-bottom:16px}.base-grid{display:grid;grid-template-columns:2fr 1fr 1fr 1fr;gap:16px}.base-grid :deep(.el-select){width:100%}.designer-panel{padding-top:8px}.advanced-json{margin-top:20px}.json-grid{display:grid;grid-template-columns:1fr 1fr;gap:14px;margin:12px 0}.mono :deep(textarea){font-family:"Cascadia Code",Consolas,monospace;font-size:12px}.submit-bar{position:sticky;bottom:0;display:flex;justify-content:flex-end;gap:10px;margin-top:16px;padding:14px;border:1px solid var(--line);background:rgba(250,251,248,.95);box-shadow:var(--shadow);z-index:3}@media(max-width:900px){.base-grid,.json-grid{grid-template-columns:1fr}}
</style>

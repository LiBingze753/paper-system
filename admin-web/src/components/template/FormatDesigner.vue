<script setup>
import { computed, ref, watch } from 'vue'
import { createDefaultFormat, normalizeTemplateModel } from './templateModel'

const props = defineProps({
  modelValue: { type: Object, required: true },
  paperType: { type: String, default: 'graduation' },
})
const emit = defineEmits(['update:modelValue'])

function sanitize(value) {
  return normalizeTemplateModel({
    structure: [],
    format: value || createDefaultFormat(props.paperType),
  }, props.paperType).format
}

const local = ref(sanitize(props.modelValue))
let syncing = false
watch([() => props.modelValue, () => props.paperType], ([value]) => {
  syncing = true
  local.value = sanitize(value)
  syncing = false
}, { deep: true })
watch(local, (value) => {
  if (!syncing) emit('update:modelValue', JSON.parse(JSON.stringify(value)))
}, { deep: true })

const alignments = [
  { value: 'left', label: '左对齐' }, { value: 'center', label: '居中' },
  { value: 'right', label: '右对齐' }, { value: 'justify', label: '两端对齐' },
]
const activeNames = ref(['page', 'text'])
const styleRows = computed(() => {
  const headings = local.value?.headings || {}
  return [
    { key: 'body', label: '正文', style: local.value?.body || {} },
    { key: 'h1', label: '一级标题', style: headings.h1 || {} },
    { key: 'h2', label: '二级标题', style: headings.h2 || {} },
    { key: 'h3', label: '三级标题', style: headings.h3 || {} },
  ]
})
</script>

<template>
  <el-collapse v-model="activeNames" class="format-designer">
    <el-collapse-item name="page" title="页面与页边距">
      <div class="form-grid page-grid">
        <el-form-item label="纸张"><el-select v-model="local.page.size"><el-option label="A4" value="A4" /></el-select></el-form-item>
        <el-form-item label="上边距 (mm)"><el-input-number v-model="local.page.margins.topMm" :min="1" :max="60" :precision="1" /></el-form-item>
        <el-form-item label="下边距 (mm)"><el-input-number v-model="local.page.margins.bottomMm" :min="1" :max="60" :precision="1" /></el-form-item>
        <el-form-item label="左边距 (mm)"><el-input-number v-model="local.page.margins.leftMm" :min="1" :max="60" :precision="1" /></el-form-item>
        <el-form-item label="右边距 (mm)"><el-input-number v-model="local.page.margins.rightMm" :min="1" :max="60" :precision="1" /></el-form-item>
        <el-form-item label="页眉距离 (mm)"><el-input-number v-model="local.page.headerDistanceMm" :min="5" :max="50" /></el-form-item>
        <el-form-item label="页脚距离 (mm)"><el-input-number v-model="local.page.footerDistanceMm" :min="5" :max="50" /></el-form-item>
        <el-form-item label="首页不同"><el-switch v-model="local.page.differentFirstPage" /></el-form-item>
      </div>
    </el-collapse-item>
    <el-collapse-item name="text" title="正文与标题样式">
      <div v-for="row in styleRows" :key="row.key" class="style-row">
        <strong>{{ row.label }}</strong>
        <el-input v-model="row.style.fontFamilyZh" placeholder="中文字体" />
        <el-input v-model="row.style.fontFamilyEn" placeholder="英文字体" />
        <el-input-number v-model="row.style.fontSizePt" :min="6" :max="72" :precision="1" />
        <el-select v-model="row.style.alignment"><el-option v-for="item in alignments" :key="item.value" :label="item.label" :value="item.value" /></el-select>
        <el-input-number v-model="row.style.lineSpacing" :min="1" :max="3" :step="0.25" :precision="2" />
        <el-input-number v-model="row.style.firstLineIndentChars" :min="0" :max="10" :precision="1" />
        <el-checkbox v-model="row.style.bold">粗体</el-checkbox>
      </div>
      <div class="style-legend"><span>字体</span><span>西文字体</span><span>字号 pt</span><span>对齐</span><span>行距</span><span>首行缩进字符</span></div>
    </el-collapse-item>
    <el-collapse-item name="header" title="页眉、页脚与页码">
      <div class="form-grid">
        <el-form-item label="启用页眉"><el-switch v-model="local.header.enabled" /></el-form-item>
        <el-form-item label="页眉文字"><el-input v-model="local.header.text" maxlength="200" /></el-form-item>
        <el-form-item label="页眉对齐"><el-select v-model="local.header.alignment"><el-option v-for="item in alignments.slice(0,3)" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="启用页脚"><el-switch v-model="local.footer.enabled" /></el-form-item>
        <el-form-item label="页脚文字"><el-input v-model="local.footer.text" maxlength="200" /></el-form-item>
        <el-form-item label="页脚对齐"><el-select v-model="local.footer.alignment"><el-option v-for="item in alignments.slice(0,3)" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="显示页码"><el-switch v-model="local.footer.pageNumber.enabled" /></el-form-item>
        <el-form-item label="页码起始"><el-input-number v-model="local.footer.pageNumber.startAt" :min="1" :max="10000" /></el-form-item>
        <el-form-item label="页码格式"><el-select v-model="local.footer.pageNumber.format"><el-option label="1, 2, 3" value="decimal" /><el-option label="i, ii, iii" value="roman-lower" /><el-option label="I, II, III" value="roman-upper" /></el-select></el-form-item>
      </div>
    </el-collapse-item>
    <el-collapse-item name="references" title="参考文献格式">
      <div class="form-grid">
        <el-form-item label="著录样式"><el-select v-model="local.references.style"><el-option label="GB/T 7714-2015" value="GB/T 7714-2015" /><el-option label="APA" value="APA" /><el-option label="MLA" value="MLA" /></el-select></el-form-item>
        <el-form-item label="字号 (pt)"><el-input-number v-model="local.references.fontSizePt" :min="6" :max="36" :precision="1" /></el-form-item>
        <el-form-item label="行距"><el-input-number v-model="local.references.lineSpacing" :min="1" :max="3" :step="0.25" /></el-form-item>
        <el-form-item label="悬挂缩进字符"><el-input-number v-model="local.references.hangingIndentChars" :min="0" :max="10" /></el-form-item>
      </div>
    </el-collapse-item>
  </el-collapse>
</template>

<style scoped>
.form-grid { display:grid; grid-template-columns:repeat(3,minmax(180px,1fr)); gap:0 18px; }.page-grid{grid-template-columns:repeat(4,minmax(160px,1fr))}
.style-row { display:grid; grid-template-columns:80px 1fr 1.2fr 120px 130px 110px 130px 70px; gap:8px; align-items:center; margin-bottom:10px; }
.style-legend { display:grid; grid-template-columns:80px 1fr 1.2fr 120px 130px 110px 130px; gap:8px; margin-left:88px; color:var(--muted); font-size:11px; }
@media(max-width:1100px){.form-grid,.page-grid{grid-template-columns:repeat(2,1fr)}.style-row{grid-template-columns:80px repeat(3,1fr)}.style-legend{display:none}}
</style>

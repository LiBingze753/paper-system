<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api/client'
import PaperPages from '../components/preview/PaperPages.vue'
import { buildPreviewDocument } from '../components/preview/previewModel'

const route = useRoute()
const router = useRouter()
const paperId = Number(route.params.id)
const loading = ref(false)
const error = ref('')
const document = ref('')
const pages = ref(null)
const urls = reactive({})

function releaseUrls() {
  Object.values(urls).forEach((url) => URL.revokeObjectURL(url))
  Object.keys(urls).forEach((key) => delete urls[key])
}

async function load() {
  loading.value = true
  error.value = ''
  releaseUrls()
  try {
    const response = await api.previewPaper(paperId)
    await Promise.all((response.resourceIds || []).map(async (id) => {
      try { urls[id] = URL.createObjectURL(await api.resourceContent(id)) }
      catch { /* The preview model renders an explicit per-image failure. */ }
    }))
    document.value = buildPreviewDocument(response, urls)
  } catch (failure) {
    error.value = failure.message || '预览加载失败'
    ElMessage.error(error.value)
  } finally { loading.value = false }
}

onMounted(load)
onBeforeUnmount(releaseUrls)
</script>

<template>
  <div>
    <header class="page-head preview-head">
      <div><p class="page-kicker">FULL PAPER PREVIEW</p><h1 class="page-title">整篇分页预览</h1><p class="page-desc">封面、章节、图片、表格、引用与参考文献均使用冻结模板版式。</p></div>
      <div class="head-actions"><el-button @click="router.back()">返回编辑</el-button><el-button @click="load">刷新</el-button><el-button type="primary" :disabled="!document" @click="pages?.print()">打印预览</el-button></div>
    </header>
    <section v-loading="loading" class="preview-panel">
      <el-result v-if="error && !document" icon="error" title="无法生成预览" :sub-title="error"><template #extra><el-button type="primary" @click="load">重试</el-button></template></el-result>
      <PaperPages v-else-if="document" ref="pages" :document="document" />
      <el-empty v-else description="正在准备论文预览" />
    </section>
  </div>
</template>

<style scoped>
.preview-head,.head-actions{display:flex;align-items:flex-end;justify-content:space-between;gap:14px}.head-actions{justify-content:flex-end;flex-wrap:wrap}.preview-panel{min-height:600px}@media(max-width:760px){.preview-head{align-items:flex-start;flex-direction:column}}
</style>

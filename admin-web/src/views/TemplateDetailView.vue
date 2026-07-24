<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { PAPER_TYPES } from '../data/seed'
import { getTemplate, listColleges } from '../store/db'
import { api } from '../api/client'
import TemplatePreview from '../components/template/TemplatePreview.vue'

const route = useRoute()
const router = useRouter()
const detail = ref(null)
const colleges = ref([])
const versions = ref([])
const selectedVersion = ref('')

const collegeName = computed(() => colleges.value.find((c) => c.id === detail.value?.collegeId)?.name)
const typeLabel = computed(
  () => PAPER_TYPES.find((t) => t.value === detail.value?.paperType)?.label || detail.value?.paperType,
)

function flatten(nodes, depth = 1, acc = []) {
  for (const n of nodes || []) {
    acc.push({ ...n, depth })
    if (n.children?.length) flatten(n.children, depth + 1, acc)
  }
  return acc
}

const structureRows = computed(() => flatten(detail.value?.structure || []))

async function loadVersion(ver) {
  if (!detail.value?.id || !ver) return
  try {
    const data = await api.getVersion(detail.value.id, ver)
    detail.value = { ...detail.value, ...data, structure: data.structure, format: data.format }
    selectedVersion.value = ver
  } catch (e) {
    ElMessage.error(e.message || '加载版本失败')
  }
}

onMounted(async () => {
  try {
    colleges.value = await listColleges()
    const t = await getTemplate(route.params.id)
    detail.value = t
    selectedVersion.value = t.currentVersion || t.versionNo
    versions.value = await api.listVersions(t.id)
  } catch (e) {
    ElMessage.error(e.message || '模板不存在')
  }
})
</script>

<template>
  <div v-if="detail">
    <header class="page-head head-row">
      <div>
        <p class="page-kicker">范本详览</p>
        <h1 class="page-title">{{ detail.name }}</h1>
        <p class="page-desc">
          {{ collegeName }} · {{ typeLabel }} · 版本 {{ detail.currentVersion }}
        </p>
      </div>
      <div class="head-actions">
        <el-select
          v-if="versions.length"
          :model-value="selectedVersion"
          style="width: 140px"
          @change="loadVersion"
        >
          <el-option
            v-for="v in versions"
            :key="v.versionNo"
            :label="`v${v.versionNo}`"
            :value="v.versionNo"
          />
        </el-select>
        <el-button @click="router.back()">返回</el-button>
      </div>
    </header>

    <div class="grid">
      <section class="panel">
        <h3>章节结构</h3>
        <el-table :data="structureRows" size="small" empty-text="暂无章节">
          <el-table-column label="标题">
            <template #default="{ row }">
              <span :style="{ paddingLeft: `${(row.depth - 1) * 16}px` }">{{ row.title }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="key" label="键" width="140" />
          <el-table-column label="必需" width="80">
            <template #default="{ row }">{{ row.required ? '是' : '否' }}</template>
          </el-table-column>
        </el-table>
      </section>
      <section class="panel preview-panel">
        <h3>版式预览</h3>
        <TemplatePreview
          :title="detail.name"
          :paper-type="detail.paperType"
          :template-version="selectedVersion || detail.currentVersion"
          :structure="detail.structure"
          :format="detail.format"
        />
        <el-collapse class="raw-json"><el-collapse-item title="查看规范化 JSON"><pre class="mono-pre">{{ JSON.stringify(detail.format, null, 2) }}</pre></el-collapse-item></el-collapse>
      </section>
    </div>
  </div>
  <div v-else class="loading-wrap">
    <el-empty description="加载中或模板不存在" />
  </div>
</template>

<style scoped>
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  flex-wrap: wrap;
}

.head-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 4px;
}

.grid {
  display: grid;
  grid-template-columns: 0.8fr 1.2fr;
  gap: 16px;
}

h3 {
  margin: 0 0 14px;
  font-family: "Noto Serif SC", "Songti SC", serif;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.mono-pre {
  margin: 0;
  max-height: 420px;
  overflow: auto;
  background: #eef1ea;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 14px;
  color: var(--ink-soft);
}
.raw-json { margin-top:14px; }

.loading-wrap {
  padding: 48px 0;
}

@media (max-width: 960px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>

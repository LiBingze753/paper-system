<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({ modelValue: { type: Array, default: () => [] } })
const emit = defineEmits(['update:modelValue'])
const local = ref(JSON.parse(JSON.stringify(props.modelValue || [])))
let syncing = false

watch(() => props.modelValue, (value) => {
  syncing = true
  local.value = JSON.parse(JSON.stringify(value || []))
  syncing = false
}, { deep: true })
watch(local, (value) => {
  if (!syncing) emit('update:modelValue', JSON.parse(JSON.stringify(value)))
}, { deep: true })

const rows = computed(() => {
  const result = []
  const visit = (nodes, depth = 1) => nodes.forEach((item, index) => {
    result.push({ item, nodes, index, depth })
    if (item.children?.length) visit(item.children, depth + 1)
  })
  visit(local.value)
  return result
})

function allKeys() {
  return new Set(rows.value.map(({ item }) => item.key))
}

function nextKey(prefix = 'section') {
  const keys = allKeys()
  let index = 1
  while (keys.has(`${prefix}_${index}`)) index += 1
  return `${prefix}_${index}`
}

function newNode(prefix) {
  return { key: nextKey(prefix), title: '新章节', required: false, editable: true, maxLevel: 3 }
}

function addRoot() {
  local.value.push(newNode('section'))
}

function addChild(row) {
  if (row.depth >= 3) return
  if (!row.item.children) row.item.children = []
  row.item.children.push(newNode(`${row.item.key}_section`))
}

function move(row, offset) {
  const target = row.index + offset
  if (target < 0 || target >= row.nodes.length) return
  ;[row.nodes[row.index], row.nodes[target]] = [row.nodes[target], row.nodes[row.index]]
}

function remove(row) {
  row.nodes.splice(row.index, 1)
}
</script>

<template>
  <section class="structure-designer">
    <div class="designer-head">
      <div><h3>章节结构</h3><p>创建论文时按此结构固化；最多三级。</p></div>
      <el-button type="primary" plain @click="addRoot">添加一级章节</el-button>
    </div>
    <el-empty v-if="!rows.length" description="尚未配置章节" />
    <div v-else class="structure-list">
      <article v-for="row in rows" :key="`${row.item.key}-${row.depth}`" class="structure-row" :style="{ marginLeft: `${(row.depth - 1) * 28}px` }">
        <span class="level-mark">L{{ row.depth }}</span>
        <el-input v-model="row.item.key" class="key-input" placeholder="唯一键" />
        <el-input v-model="row.item.title" class="title-input" placeholder="章节标题" />
        <el-checkbox v-model="row.item.required">必填</el-checkbox>
        <el-checkbox v-model="row.item.editable">可编辑</el-checkbox>
        <el-select v-model="row.item.maxLevel" class="level-select"><el-option v-for="n in 3" :key="n" :label="`标题到 ${n} 级`" :value="n" /></el-select>
        <div class="row-actions">
          <el-button link @click="move(row, -1)">上移</el-button>
          <el-button link @click="move(row, 1)">下移</el-button>
          <el-button v-if="row.depth < 3" link type="primary" @click="addChild(row)">加子章节</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.designer-head,.structure-row,.row-actions { display:flex; align-items:center; gap:10px; }
.designer-head { justify-content:space-between; margin-bottom:14px; }
.designer-head h3 { margin:0; font-family:"Noto Serif SC",serif; }.designer-head p { margin:4px 0 0; color:var(--muted); font-size:12px; }
.structure-list { display:grid; gap:9px; }
.structure-row { padding:10px; border:1px solid var(--line); border-radius:8px; background:#fff; }
.level-mark { flex:0 0 32px; color:var(--muted); font-size:12px; }.key-input { width:150px; }.title-input { min-width:180px; flex:1; }.level-select { width:120px; }.row-actions { flex-wrap:wrap; }
@media(max-width:1100px){.structure-row{flex-wrap:wrap}.title-input{min-width:260px}.row-actions{width:100%;justify-content:flex-end}}
</style>

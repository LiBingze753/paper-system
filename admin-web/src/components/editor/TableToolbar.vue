<script setup>
const props = defineProps({ editor: { type: Object, default: null } })

function run(command, ...args) {
  const chain = props.editor?.chain().focus()
  if (!chain?.[command]) return false
  return chain[command](...args).run()
}

function insertTable() {
  return run('insertTable', { rows: 3, cols: 3, withHeaderRow: true })
}

function toggleStyle() {
  const current = props.editor?.getAttributes('table')?.tableStyle || 'grid'
  return run('updateAttributes', 'table', {
    tableStyle: current === 'three-line' ? 'grid' : 'three-line',
  })
}
</script>

<template>
  <div class="table-tools">
    <el-button size="small" @click="insertTable">插入表格</el-button>
    <template v-if="editor?.isActive('table')">
      <el-button size="small" @click="run('addRowAfter')">加行</el-button>
      <el-button size="small" @click="run('deleteRow')">删行</el-button>
      <el-button size="small" @click="run('addColumnAfter')">加列</el-button>
      <el-button size="small" @click="run('deleteColumn')">删列</el-button>
      <el-button size="small" @click="run('toggleHeaderRow')">切换表头</el-button>
      <el-button size="small" type="primary" plain @click="toggleStyle">网格/三线表</el-button>
      <el-button size="small" type="danger" plain @click="run('deleteTable')">删除表格</el-button>
    </template>
  </div>
</template>

<style scoped>
.table-tools { display:flex; flex-wrap:wrap; gap:8px; }
</style>

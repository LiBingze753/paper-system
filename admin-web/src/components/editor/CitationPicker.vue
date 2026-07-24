<script setup>
import { ref } from 'vue'

defineProps({ references: { type: Array, default: () => [] } })
const emit = defineEmits(['select'])
const selected = ref(null)

function choose(value) {
  if (value == null) return
  emit('select', Number(value))
  selected.value = null
}
</script>

<template>
  <el-select v-model="selected" class="citation-picker" size="small" placeholder="插入引用" :disabled="!references.length" @change="choose">
    <el-option
      v-for="(reference, index) in references"
      :key="reference.id"
      :value="reference.id"
      :label="`[${index + 1}] ${reference.authors}：${reference.title}`"
    />
  </el-select>
</template>

<style scoped>
.citation-picker { width:220px; }
</style>

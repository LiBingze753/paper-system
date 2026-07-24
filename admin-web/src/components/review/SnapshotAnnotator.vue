<script setup>
import { computed, ref } from 'vue'
import { buildHighlightSegments, selectionFromDom } from './selectionAnchor'

const props = defineProps({
  content: { type: String, default: '' },
  annotations: { type: Array, default: () => [] },
  selectable: { type: Boolean, default: true },
})
const emit = defineEmits(['select'])
const root = ref(null)
const segments = computed(() => buildHighlightSegments(props.content, props.annotations))

function captureSelection() {
  if (!props.selectable) return
  const anchor = selectionFromDom(root.value)
  if (anchor) emit('select', anchor)
}

function title(ids) {
  return props.annotations.filter((item) => ids.includes(item.id)).map((item) => item.content).join('\n')
}
</script>

<template>
  <div ref="root" class="snapshot-text" @mouseup="captureSelection" @keyup="captureSelection">
    <template v-if="segments.length">
      <template v-for="(segment, index) in segments" :key="index">
        <mark v-if="segment.annotationIds.length" :title="title(segment.annotationIds)">{{ segment.text }}</mark>
        <template v-else>{{ segment.text }}</template>
      </template>
    </template>
    <span v-else class="empty">（本章节暂无正文）</span>
  </div>
</template>

<style scoped>
.snapshot-text{white-space:pre-wrap;font:16px/1.9 "Noto Serif SC","Songti SC",serif;user-select:text;cursor:text}.snapshot-text mark{background:#ffe59a;border-bottom:2px solid #d29b21;padding:1px 0}.empty{color:var(--muted)}
</style>

<script setup>
import { ref } from 'vue'

defineProps({ document: { type: String, required: true } })
const frame = ref(null)
defineExpose({ print: () => frame.value?.contentWindow?.print() })
</script>

<template>
  <iframe ref="frame" class="paper-frame" title="论文整篇预览" :srcdoc="document" sandbox="allow-same-origin allow-modals" />
</template>

<style scoped>
.paper-frame { display:block; width:100%; height:calc(100vh - 180px); min-height:720px; border:1px solid var(--line); border-radius:8px; background:#d7dcd2; }
</style>

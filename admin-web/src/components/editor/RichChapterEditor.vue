<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import StarterKit from '@tiptap/starter-kit'
import TextAlign from '@tiptap/extension-text-align'
import { TableCell, TableHeader, TableRow } from '@tiptap/extension-table'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { ElMessageBox } from 'element-plus'
import AcademicTable from './AcademicTable'
import CitationNode from './CitationNode'
import CitationPicker from './CitationPicker.vue'
import FirstLineIndent from './FirstLineIndent'
import ImageNode, { buildImageNode } from './ImageNode'
import TableToolbar from './TableToolbar.vue'
import { applyAlignment, applyBlockStyle, applyFirstLineIndent, toolbarState } from './editorCommands'
import { normalizeChapterContent, serializeDocument } from './editorSchema'
import { citationLabel } from './referenceLabels'

const props = defineProps({
  modelValue: { type: [String, Object], default: '' },
  legacyContent: { type: String, default: '' },
  editable: { type: Boolean, default: true },
  textOnly: { type: Boolean, default: false },
  references: { type: Array, default: () => [] },
  resourceUrls: { type: Object, default: () => ({}) },
})

const emit = defineEmits(['update:modelValue', 'change'])
const stateVersion = ref(0)

function currentContent() {
  return normalizeChapterContent({ contentJson: props.modelValue, content: props.legacyContent })
}

function editorExtensions() {
  const extensions = [
    StarterKit.configure({
      heading: { levels: [1, 2, 3] },
      ...(props.textOnly ? { bulletList: false, orderedList: false, listItem: false } : {}),
    }),
    TextAlign.configure({ types: ['heading', 'paragraph'] }),
    FirstLineIndent,
    CitationNode.configure({ labelResolver: (referenceId) => citationLabel(referenceId, props.references) }),
  ]
  if (!props.textOnly) {
    extensions.push(
      ImageNode.configure({ resourceUrl: (resourceId) => props.resourceUrls?.[resourceId] || '' }),
      AcademicTable.configure({ resizable: true }),
      TableRow,
      TableHeader,
      TableCell,
    )
  }
  return extensions
}

const editor = useEditor({
  content: currentContent(),
  editable: props.editable,
  extensions: editorExtensions(),
  editorProps: {
    attributes: {
      class: 'rich-paper-content',
      spellcheck: 'true',
      'aria-label': '章节正文编辑器',
    },
  },
  onUpdate: ({ editor: activeEditor }) => {
    const value = serializeDocument(activeEditor.getJSON())
    emit('update:modelValue', value)
    emit('change', value)
    stateVersion.value += 1
  },
  onSelectionUpdate: () => { stateVersion.value += 1 },
  onTransaction: () => { stateVersion.value += 1 },
})

const state = computed(() => {
  stateVersion.value
  return toolbarState(editor.value)
})

watch(() => props.editable, (value) => editor.value?.setEditable(value))
watch(() => props.modelValue, () => {
  if (!editor.value) return
  const incoming = currentContent()
  if (serializeDocument(editor.value.getJSON()) !== serializeDocument(incoming)) {
    editor.value.commands.setContent(incoming, { emitUpdate: false })
    stateVersion.value += 1
  }
})
watch(() => props.references, () => {
  if (editor.value) editor.value.commands.setContent(editor.value.getJSON(), { emitUpdate: false })
}, { deep: true })

function setBlock(value) {
  applyBlockStyle(editor.value, value)
  stateVersion.value += 1
}

function toggleIndent() {
  applyFirstLineIndent(editor.value, state.value.firstLineIndent > 0 ? 0 : 2)
}

function insertCitation(referenceId) {
  return editor.value?.chain().focus().insertContent({
    type: 'citation',
    attrs: { referenceId: Number(referenceId) },
  }).run()
}

function insertImage(resource) {
  return editor.value?.chain().focus().insertContent(buildImageNode(resource)).run()
}

function updateImage(attributes) {
  return editor.value?.chain().focus().updateAttributes('image', attributes).run()
}

async function editImageCaption() {
  const current = editor.value?.getAttributes('image')?.caption || ''
  try {
    const result = await ElMessageBox.prompt('请输入图片题注', '编辑图片题注', {
      inputValue: current,
      inputValidator: (value) => value.length <= 200 || '题注不能超过 200 个字符',
    })
    updateImage({ caption: result.value })
  } catch {
    // User cancelled the prompt.
  }
}

function resizeImage(offset) {
  const current = Number(editor.value?.getAttributes('image')?.widthPercent || 70)
  updateImage({ widthPercent: Math.max(10, Math.min(100, current + offset)) })
}

defineExpose({
  editor,
  focus: () => editor.value?.commands.focus(),
  getJSON: () => editor.value?.getJSON(),
  insertImage,
  insertCitation,
})

onBeforeUnmount(() => editor.value?.destroy())
</script>

<template>
  <div class="rich-editor" :class="{ readonly: !editable }">
    <div v-if="editable" class="rich-toolbar" role="toolbar" aria-label="正文格式工具栏">
      <el-select :model-value="state.block" class="block-select" size="small" @change="setBlock">
        <el-option label="正文" value="paragraph" />
        <el-option label="一级标题" value="heading-1" />
        <el-option label="二级标题" value="heading-2" />
        <el-option label="三级标题" value="heading-3" />
      </el-select>
      <el-button size="small" :type="state.bold ? 'primary' : 'default'" @click="editor?.chain().focus().toggleBold().run()">粗体</el-button>
      <el-button-group>
        <el-button size="small" :type="state.alignment === 'left' ? 'primary' : 'default'" @click="applyAlignment(editor, 'left')">左对齐</el-button>
        <el-button size="small" :type="state.alignment === 'center' ? 'primary' : 'default'" @click="applyAlignment(editor, 'center')">居中</el-button>
        <el-button size="small" :type="state.alignment === 'right' ? 'primary' : 'default'" @click="applyAlignment(editor, 'right')">右对齐</el-button>
        <el-button size="small" :type="state.alignment === 'justify' ? 'primary' : 'default'" @click="applyAlignment(editor, 'justify')">两端对齐</el-button>
      </el-button-group>
      <el-button size="small" :type="state.firstLineIndent > 0 ? 'primary' : 'default'" @click="toggleIndent">首行缩进</el-button>
      <el-button size="small" @click="editor?.chain().focus().undo().run()">撤销</el-button>
      <el-button size="small" @click="editor?.chain().focus().redo().run()">重做</el-button>
      <CitationPicker :references="references" @select="insertCitation" />
      <TableToolbar v-if="!textOnly" :editor="editor" />
      <template v-if="!textOnly && editor?.isActive('image')">
        <el-button size="small" @click="updateImage({ alignment: 'left' })">图片左对齐</el-button>
        <el-button size="small" @click="updateImage({ alignment: 'center' })">图片居中</el-button>
        <el-button size="small" @click="updateImage({ alignment: 'right' })">图片右对齐</el-button>
        <el-button size="small" @click="resizeImage(-10)">缩小图片</el-button>
        <el-button size="small" @click="resizeImage(10)">放大图片</el-button>
        <el-button size="small" @click="editImageCaption">编辑题注</el-button>
      </template>
    </div>
    <EditorContent :editor="editor" />
  </div>
</template>

<style scoped>
.rich-editor { overflow:hidden; border:1px solid var(--line); border-radius:8px; background:#fff; }
.rich-toolbar { display:flex; flex-wrap:wrap; align-items:center; gap:8px; padding:10px 12px; border-bottom:1px solid var(--line); background:#f3f5ef; }
.block-select { width:128px; }
.rich-editor :deep(.rich-paper-content) { min-height:430px; padding:26px 32px; outline:none; color:var(--ink); font-family:"Noto Serif SC","Songti SC",serif; font-size:16px; line-height:1.9; white-space:pre-wrap; }
.rich-editor :deep(.rich-paper-content p) { margin:0 0 .75em; }
.rich-editor :deep(.rich-paper-content h1) { margin:1.2em 0 .8em; font-size:24px; }
.rich-editor :deep(.rich-paper-content h2) { margin:1.1em 0 .7em; font-size:21px; }
.rich-editor :deep(.rich-paper-content h3) { margin:1em 0 .6em; font-size:18px; }
.rich-editor :deep(.rich-paper-content .paper-citation) { margin:0 2px; padding:0 3px; color:var(--brand); border-radius:3px; background:var(--paper-deep); }
.rich-editor :deep(.rich-paper-content .paper-image) { display:block; margin:20px auto; padding:8px; text-align:center; border:1px solid transparent; }
.rich-editor :deep(.rich-paper-content .paper-image.ProseMirror-selectednode) { border-color:var(--brand); background:var(--paper); }
.rich-editor :deep(.rich-paper-content .paper-image.align-left) { margin-left:0; margin-right:auto; }
.rich-editor :deep(.rich-paper-content .paper-image.align-right) { margin-left:auto; margin-right:0; }
.rich-editor :deep(.rich-paper-content .paper-image img) { display:block; width:100%; max-height:520px; object-fit:contain; }
.rich-editor :deep(.rich-paper-content .paper-image figcaption) { margin-top:6px; color:var(--muted); font-size:13px; }
.rich-editor :deep(.rich-paper-content table) { width:100%; margin:18px 0; border-collapse:collapse; table-layout:fixed; }
.rich-editor :deep(.rich-paper-content th), .rich-editor :deep(.rich-paper-content td) { min-width:60px; padding:7px 9px; border:1px solid #59636b; vertical-align:top; }
.rich-editor :deep(.rich-paper-content table[data-table-style="three-line"]) { border-top:2px solid #111; border-bottom:2px solid #111; }
.rich-editor :deep(.rich-paper-content table[data-table-style="three-line"] th) { border:0; border-bottom:1px solid #111; }
.rich-editor :deep(.rich-paper-content table[data-table-style="three-line"] td) { border:0; }
.rich-editor :deep(.rich-paper-content p.is-editor-empty:first-child::before) { content:"输入章节正文…"; float:left; height:0; color:#a0a69c; pointer-events:none; }
.rich-editor.readonly { background:var(--paper); }
.rich-editor.readonly :deep(.rich-paper-content) { min-height:240px; }
</style>

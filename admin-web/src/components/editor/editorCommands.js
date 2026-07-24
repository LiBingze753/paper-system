const DEFAULT_STATE = Object.freeze({
  block: 'paragraph',
  bold: false,
  alignment: 'left',
  firstLineIndent: 0,
})

export function toolbarState(editor) {
  if (!editor) return { ...DEFAULT_STATE }
  let block = 'paragraph'
  for (const level of [1, 2, 3]) {
    if (editor.isActive('heading', { level })) {
      block = `heading-${level}`
      break
    }
  }
  const paragraphAttrs = editor.getAttributes('paragraph') || {}
  const headingAttrs = editor.getAttributes('heading') || {}
  return {
    block,
    bold: editor.isActive('bold'),
    alignment: paragraphAttrs.textAlign || headingAttrs.textAlign || 'left',
    firstLineIndent: Number(paragraphAttrs.firstLineIndent || 0),
  }
}

export function applyBlockStyle(editor, block) {
  if (!editor) return false
  const chain = editor.chain().focus()
  if (block === 'paragraph') return chain.setParagraph().run()
  const level = Number(String(block).replace('heading-', ''))
  if (![1, 2, 3].includes(level)) return false
  return chain.toggleHeading({ level }).run()
}

export function applyAlignment(editor, alignment) {
  if (!editor || !['left', 'center', 'right', 'justify'].includes(alignment)) return false
  return editor.chain().focus().setTextAlign(alignment).run()
}

export function applyFirstLineIndent(editor, value) {
  if (!editor) return false
  const indent = Math.max(0, Math.min(10, Number(value) || 0))
  return editor.chain().focus().setFirstLineIndent(indent).run()
}

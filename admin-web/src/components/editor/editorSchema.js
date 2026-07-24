export function emptyDocument() {
  return {
    type: 'doc',
    content: [{ type: 'paragraph', content: [] }],
  }
}

export function plainTextToDocument(value = '') {
  const text = String(value ?? '').replace(/\r\n?/g, '\n')
  if (!text) return emptyDocument()
  const blocks = text.split('\n\n')
  const content = []
  blocks.forEach((block, index) => {
    if (index > 0) content.push({ type: 'paragraph', content: [] })
    if (block || index === blocks.length - 1) {
      content.push({
        type: 'paragraph',
        content: block ? [{ type: 'text', text: block }] : [],
      })
    }
  })
  return { type: 'doc', content: content.length ? content : emptyDocument().content }
}

export function normalizeChapterContent(chapter = {}) {
  const raw = chapter.contentJson
  if (raw) {
    try {
      const parsed = typeof raw === 'string' ? JSON.parse(raw) : structuredClone(raw)
      if (parsed?.type === 'doc' && Array.isArray(parsed.content)) return parsed
    } catch {
      // Fall through to the legacy field. The server remains the final validator.
    }
  }
  return plainTextToDocument(chapter.content || '')
}

export function serializeDocument(document) {
  return JSON.stringify(JSON.parse(JSON.stringify(document || emptyDocument())))
}

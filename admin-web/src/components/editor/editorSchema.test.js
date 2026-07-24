import { describe, expect, it } from 'vitest'
import {
  emptyDocument,
  normalizeChapterContent,
  plainTextToDocument,
  serializeDocument,
} from './editorSchema'

describe('editorSchema', () => {
  it('uses server rich content as the source of truth', () => {
    const chapter = {
      content: 'stale plain text',
      contentJson: '{"type":"doc","content":[{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"Structured"}]}]}',
    }

    expect(normalizeChapterContent(chapter)).toEqual({
      type: 'doc',
      content: [{
        type: 'heading',
        attrs: { level: 2 },
        content: [{ type: 'text', text: 'Structured' }],
      }],
    })
  })

  it('converts legacy text into paragraphs without losing single line breaks', () => {
    expect(plainTextToDocument('line one\nline two\n\nlast')).toEqual({
      type: 'doc',
      content: [
        { type: 'paragraph', content: [{ type: 'text', text: 'line one\nline two' }] },
        { type: 'paragraph', content: [] },
        { type: 'paragraph', content: [{ type: 'text', text: 'last' }] },
      ],
    })
  })

  it('falls back safely when old or malformed payloads are received', () => {
    expect(normalizeChapterContent({ contentJson: 'broken', content: 'legacy' }))
      .toEqual(plainTextToDocument('legacy'))
    expect(normalizeChapterContent({})).toEqual(emptyDocument())
  })

  it('serializes a detached copy so editor mutation cannot change chapter state', () => {
    const document = emptyDocument()
    const serialized = serializeDocument(document)
    document.content.push({ type: 'paragraph', content: [] })

    expect(JSON.parse(serialized).content).toHaveLength(1)
  })
})

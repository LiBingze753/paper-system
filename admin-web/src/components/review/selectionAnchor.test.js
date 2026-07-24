import { describe, expect, it } from 'vitest'
import { buildHighlightSegments, normalizeSelection } from './selectionAnchor'

describe('快照精确批注选区', () => {
  it('把浏览器选区规范化为快照 UTF-16 偏移', () => {
    expect(normalizeSelection('第一段正文。第二段结论。', 6, 11)).toEqual({
      rangeStart: 6,
      rangeEnd: 11,
      selectedText: '第二段结论',
    })
  })

  it('拒绝折叠或越界选区', () => {
    expect(normalizeSelection('正文', 1, 1)).toBeNull()
    expect(normalizeSelection('正文', -1, 2)).toBeNull()
    expect(normalizeSelection('正文', 0, 3)).toBeNull()
  })

  it('把有效批注区间切分为可高亮文本段并忽略旧章节级批注', () => {
    const segments = buildHighlightSegments('abcdef', [
      { id: 1, rangeStart: 1, rangeEnd: 3, selectedText: 'bc' },
      { id: 2, rangeStart: 0, rangeEnd: 0, selectedText: null },
    ])

    expect(segments).toEqual([
      { text: 'a', annotationIds: [] },
      { text: 'bc', annotationIds: [1] },
      { text: 'def', annotationIds: [] },
    ])
  })
})

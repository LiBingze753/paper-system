import { describe, expect, it } from 'vitest'
import { buildImageNode } from './ImageNode'
import { normalizeChapterContent, serializeDocument } from './editorSchema'

describe('rich content round trip', () => {
  it('preserves positioned images, three-line tables and citations', () => {
    const document = {
      type: 'doc',
      content: [
        { type: 'paragraph', content: [{ type: 'text', text: 'Before' }] },
        buildImageNode({ id: 7, caption: 'Figure 1' }),
        {
          type: 'table',
          attrs: { tableStyle: 'three-line', caption: 'Table 1' },
          content: [{
            type: 'tableRow',
            content: [{
              type: 'tableHeader',
              attrs: { colspan: 1, rowspan: 1, colwidth: null },
              content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Name' }] }],
            }],
          }],
        },
        { type: 'paragraph', content: [{ type: 'citation', attrs: { referenceId: 9 } }] },
      ],
    }

    const restored = normalizeChapterContent({ contentJson: serializeDocument(document) })

    expect(restored).toEqual(document)
    expect(restored.content[1]).toMatchObject({ type: 'image', attrs: { resourceId: 7 } })
    expect(restored.content[2].attrs.tableStyle).toBe('three-line')
    expect(restored.content[3].content[0].attrs.referenceId).toBe(9)
  })
})

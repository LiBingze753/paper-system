import { describe, expect, it } from 'vitest'
import { buildPreviewDocument, pageStyleVariables } from './previewModel'

describe('previewModel', () => {
  it('replaces only declared resource placeholders with controlled blob URLs', () => {
    const xhtml = '<html><head><style>body{color:#111}</style></head><body>'
      + '<figure data-resource-id="4"><div class="resource-placeholder">图片资源 4</div><figcaption>图 1</figcaption></figure>'
      + '<figure data-resource-id="9"><div class="resource-placeholder">图片资源 9</div></figure>'
      + '</body></html>'

    const rendered = buildPreviewDocument({ xhtml, resourceIds: [4, 9], page: { margins: {} } }, { 4: 'blob:trusted-4' })

    expect(rendered).toContain('<img src="blob:trusted-4"')
    expect(rendered).toContain('资源 9 加载失败')
    expect(rendered).toContain('@media screen')
    expect(rendered).not.toContain('<script')
  })

  it('returns page CSS variables with validated millimetre units', () => {
    expect(pageStyleVariables({ margins: { topMm: 25.4, rightMm: 31.7, bottomMm: 25.4, leftMm: 31.7 } }))
      .toEqual({
        '--page-margin-top': '25.4mm',
        '--page-margin-right': '31.7mm',
        '--page-margin-bottom': '25.4mm',
        '--page-margin-left': '31.7mm',
      })
  })

  it('rejects preview payloads that are not server XHTML documents', () => {
    expect(() => buildPreviewDocument({ xhtml: '<script>alert(1)</script>', resourceIds: [] }, {}))
      .toThrow('预览文档无效')
  })
})

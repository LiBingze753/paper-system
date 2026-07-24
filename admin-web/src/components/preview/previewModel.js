function mm(value, fallback) {
  const number = Number(value)
  return Number.isFinite(number) && number >= 5 && number <= 60 ? `${number}mm` : fallback
}

export function pageStyleVariables(page = {}) {
  const margins = page.margins || {}
  return {
    '--page-margin-top': mm(margins.topMm, '25.4mm'),
    '--page-margin-right': mm(margins.rightMm, '31.7mm'),
    '--page-margin-bottom': mm(margins.bottomMm, '25.4mm'),
    '--page-margin-left': mm(margins.leftMm, '31.7mm'),
  }
}

function escapeAttribute(value) {
  return String(value).replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;')
}

export function buildPreviewDocument(response = {}, resourceUrls = {}) {
  let xhtml = String(response.xhtml || '')
  if (!/^(?:<!DOCTYPE html>)?<html\b/i.test(xhtml) || /<script\b/i.test(xhtml) || /\son\w+\s*=/i.test(xhtml)) {
    throw new Error('预览文档无效')
  }
  const declared = new Set((response.resourceIds || []).map(String))
  xhtml = xhtml.replace(
    /<div class="resource-placeholder">图片资源 (\d+)<\/div>/g,
    (match, id) => {
      if (!declared.has(String(id))) return '<div class="resource-error">未声明的图片资源</div>'
      const url = resourceUrls[id]
      if (typeof url === 'string' && url.startsWith('blob:')) {
        return `<img src="${escapeAttribute(url)}" alt="论文图片 ${id}"/>`
      }
      return `<div class="resource-error">资源 ${id} 加载失败</div>`
    },
  )
  const variables = pageStyleVariables(response.page)
  const screenCss = `
    @media screen {
      html { background:#d7dcd2; }
      body { padding:12mm 0; background:#d7dcd2; }
      .cover-page, .paper-body > .chapter, .paper-body > .references {
        position:relative; width:210mm; min-height:297mm; margin:0 auto 10mm;
        padding:var(--page-margin-top) var(--page-margin-right) var(--page-margin-bottom) var(--page-margin-left);
        overflow:hidden; background:#fff; box-shadow:0 6px 26px rgba(0,0,0,.16);
      }
      .cover-page { padding-top:45mm; }
      .running-header, .running-footer { display:none; }
      .paper-body { display:contents; }
      .paper-image img { display:block; width:100%; max-height:220mm; object-fit:contain; }
      .resource-error { padding:12mm; border:1px dashed #b44; color:#922; text-align:center; }
    }`
  const rootVariables = `:root{${Object.entries(variables).map(([key, value]) => `${key}:${value}`).join(';')}}`
  return xhtml.replace('</style>', `${rootVariables}${screenCss}</style>`)
}

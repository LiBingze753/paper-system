import { isFormalCoursePaper } from '../../composables/paperRules'

const FORMAL_COURSE_KEYS = [
  'cover',
  'report_summary',
  'summary_methods',
  'summary_best_performance',
  'summary_word_count',
  'summary_code_lines',
  'body',
  'report_body',
  'references',
]

function collectKeys(nodes = [], keys = new Set()) {
  for (const node of nodes || []) {
    keys.add(String(node?.key || ''))
    if (node?.children?.length) collectKeys(node.children, keys)
  }
  return keys
}

function unit(value, suffix, fallback) {
  const number = Number(value)
  return `${Number.isFinite(number) ? number : fallback}${suffix}`
}

export function isFormalCoursePreview(paperType, structure = [], templateVersion = '') {
  if (!isFormalCoursePaper({ paperType, templateVersion })) return false
  const keys = collectKeys(structure)
  return FORMAL_COURSE_KEYS.every((key) => keys.has(key))
}

export function buildTemplatePageStyle(format = {}) {
  const margins = format.page?.margins || {}
  const body = format.body || {}
  return {
    width: '210mm',
    minHeight: '297mm',
    padding: [
      unit(margins.topMm, 'mm', 25.4),
      unit(margins.rightMm, 'mm', 31.7),
      unit(margins.bottomMm, 'mm', 25.4),
      unit(margins.leftMm, 'mm', 31.7),
    ].join(' '),
    fontFamily: `${body.fontFamilyZh || '宋体'}, ${body.fontFamilyEn || 'Times New Roman'}, serif`,
    fontSize: unit(body.fontSizePt, 'pt', 12),
    lineHeight: Number(body.lineSpacing) || 1.5,
    textAlign: body.alignment || 'justify',
  }
}

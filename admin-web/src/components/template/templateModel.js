const FONT_SIZE_MAP = {
  初号: 42, 小初: 36, 一号: 26, 小一: 24, 二号: 22, 小二: 18,
  三号: 16, 小三: 15, 四号: 14, 小四: 12, 五号: 10.5, 小五: 9,
}

/** 西财正式课程论文：固定封面和摘要，正文标题与内容由学生自行确定 */
const COURSE_REQUIRED_SECTIONS = [
  'cover', 'report_summary',
  'summary_methods', 'summary_best_performance', 'summary_word_count', 'summary_code_lines',
  'body', 'report_body',
  'references',
]
/** 毕业论文 / 项目论文：保留完整固定章节 */
const THESIS_REQUIRED_SECTIONS = [
  'cover', 'originality', 'abstract_zh', 'keywords_zh', 'abstract_en',
  'keywords_en', 'body', 'references', 'appendix',
]
const REQUIRED_SECTIONS = {
  course: COURSE_REQUIRED_SECTIONS,
  graduation: THESIS_REQUIRED_SECTIONS,
  project: THESIS_REQUIRED_SECTIONS,
}

function clone(value) {
  return JSON.parse(JSON.stringify(value))
}

function node(key, title, options = {}) {
  return {
    key,
    title,
    required: options.required ?? true,
    editable: options.editable ?? true,
    maxLevel: options.maxLevel ?? 3,
    ...(options.children?.length ? { children: options.children } : {}),
  }
}

export function createDefaultStructure(paperType = 'graduation') {
  if (paperType === 'course') {
    return clone([
      node('cover', '封面', { editable: false, maxLevel: 1 }),
      node('report_summary', '报告摘要', {
        editable: false,
        maxLevel: 1,
        children: [
          node('summary_methods', '主要模型方法', { maxLevel: 1 }),
          node('summary_best_performance', '模型的最佳性能', { maxLevel: 1 }),
          node('summary_word_count', '报告总字数', { maxLevel: 1 }),
          node('summary_code_lines', '代码行数', { maxLevel: 1 }),
        ],
      }),
      node('body', '报告正文', {
        editable: false,
        maxLevel: 1,
        children: [
          node('report_body', '报告正文（标题与内容由学生自行确定）', { maxLevel: 3 }),
        ],
      }),
      node('references', '参考文献', { required: false, editable: false, maxLevel: 1 }),
    ])
  }
  return clone([
    node('cover', '封面', { editable: false, maxLevel: 1 }),
    node('originality', '原创性声明', { editable: false, maxLevel: 1 }),
    node('abstract_zh', '中文摘要', { maxLevel: 1 }),
    node('keywords_zh', '中文关键词', { maxLevel: 1 }),
    node('abstract_en', '英文摘要', { maxLevel: 1 }),
    node('keywords_en', '英文关键词', { maxLevel: 1 }),
    node('body', '正文', {
      children: [
        node('chapter_1', '第1章 绪论'),
        node('chapter_2', '第2章 研究与设计'),
        node('chapter_3', '第3章 实现与分析'),
        node('chapter_4', '第4章 总结与展望'),
      ],
    }),
    node('references', '参考文献', { maxLevel: 1 }),
    node('appendix', '附录', { required: false, maxLevel: 2 }),
    node('acknowledgements', '致谢', { required: false, maxLevel: 1 }),
  ])
}

/** @param {'course'|'graduation'|'project'} [paperType] */
export function createDefaultFormat(paperType = 'graduation') {
  const paragraph = (overrides = {}) => ({
    fontFamilyZh: '宋体',
    fontFamilyEn: 'Times New Roman',
    fontSizePt: 12,
    bold: false,
    alignment: 'justify',
    lineSpacing: 1.5,
    firstLineIndentChars: 2,
    spaceBeforePt: 0,
    spaceAfterPt: 0,
    ...overrides,
  })
  if (paperType === 'course') {
    return {
      page: {
        size: 'A4',
        margins: { topMm: 20, bottomMm: 4.3, leftMm: 31.7, rightMm: 31.7 },
        headerDistanceMm: 15,
        footerDistanceMm: 15,
        differentFirstPage: false,
      },
      body: paragraph({
        lineSpacing: 1.5,
        firstLineIndentChars: 0,
        spaceBeforePt: 4,
        spaceAfterPt: 4,
      }),
      headings: {
        h1: paragraph({
          fontSizePt: 16, bold: true, alignment: 'left', lineSpacing: 1.5,
          firstLineIndentChars: 0, spaceBeforePt: 6, spaceAfterPt: 6,
        }),
        h2: paragraph({
          fontSizePt: 14, bold: true, alignment: 'left', lineSpacing: 1.5,
          firstLineIndentChars: 0, spaceBeforePt: 10, spaceAfterPt: 4,
        }),
        h3: paragraph({
          fontSizePt: 12, bold: true, alignment: 'left', lineSpacing: 1,
          firstLineIndentChars: 0, spaceBeforePt: 0, spaceAfterPt: 0,
        }),
      },
      header: {
        enabled: false, text: '', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman',
        fontSizePt: 9, alignment: 'center',
      },
      footer: {
        enabled: false, text: '', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman',
        fontSizePt: 9, alignment: 'center',
        pageNumber: { enabled: false, format: 'decimal', startAt: 1, alignment: 'center' },
      },
      references: {
        style: 'GB/T 7714-2015', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman',
        fontSizePt: 10.5, lineSpacing: 1.5, hangingIndentChars: 2,
      },
    }
  }
  return {
    page: {
      size: 'A4',
      margins: { topMm: 25.4, bottomMm: 25.4, leftMm: 31.7, rightMm: 31.7 },
      headerDistanceMm: 15,
      footerDistanceMm: 15,
      differentFirstPage: true,
    },
    body: paragraph(),
    headings: {
      h1: paragraph({ fontFamilyZh: '黑体', fontSizePt: 16, bold: true, alignment: 'center', firstLineIndentChars: 0, spaceBeforePt: 12, spaceAfterPt: 12 }),
      h2: paragraph({ fontFamilyZh: '黑体', fontSizePt: 14, bold: true, alignment: 'left', firstLineIndentChars: 0, spaceBeforePt: 10, spaceAfterPt: 8 }),
      h3: paragraph({ fontFamilyZh: '黑体', fontSizePt: 12, bold: true, alignment: 'left', firstLineIndentChars: 0, spaceBeforePt: 8, spaceAfterPt: 6 }),
    },
    header: { enabled: false, text: '', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 9, alignment: 'center' },
    footer: {
      enabled: true,
      text: '',
      fontFamilyZh: '宋体',
      fontFamilyEn: 'Times New Roman',
      fontSizePt: 9,
      alignment: 'center',
      pageNumber: { enabled: true, format: 'decimal', startAt: 1, alignment: 'center' },
    },
    references: { style: 'GB/T 7714-2015', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 10.5, lineSpacing: 1.5, hangingIndentChars: 2 },
  }
}

function normalizeStructure(nodes = []) {
  return nodes.map((item, index) => ({
    key: String(item.key || `section_${index + 1}`),
    title: String(item.title || ''),
    required: Boolean(item.required ?? false),
    editable: Boolean(item.editable ?? true),
    maxLevel: Number(item.maxLevel || 3),
    ...(Array.isArray(item.children) && item.children.length
      ? { children: normalizeStructure(item.children) }
      : {}),
  }))
}

function cmToMm(value, fallback) {
  if (typeof value === 'number') return value
  const text = String(value || '').trim().toLowerCase()
  if (text.endsWith('cm')) return Number.parseFloat(text) * 10
  if (text.endsWith('mm')) return Number.parseFloat(text)
  return fallback
}

function mergeParagraph(target, source = {}) {
  return {
    ...target,
    ...Object.fromEntries(Object.entries(source || {}).filter(([, value]) => value !== undefined && value !== null)),
  }
}

function asObject(value, fallback = {}) {
  if (value == null) return fallback
  if (typeof value === 'string') {
    try {
      const parsed = JSON.parse(value)
      return parsed && typeof parsed === 'object' ? parsed : fallback
    } catch {
      return fallback
    }
  }
  return typeof value === 'object' ? value : fallback
}

function normalizeFormat(input = {}, paperType = 'graduation') {
  const raw = asObject(input, {})
  const defaults = createDefaultFormat(paperType)
  if (raw.page || raw.body || raw.headings) {
    const footerIn = asObject(raw.footer, {})
    const headerIn = asObject(raw.header, {})
    return {
      ...defaults,
      page: {
        ...defaults.page,
        ...asObject(raw.page, {}),
        margins: { ...defaults.page.margins, ...asObject(raw.page?.margins, {}) },
      },
      body: mergeParagraph(defaults.body, raw.body),
      headings: {
        h1: mergeParagraph(defaults.headings.h1, raw.headings?.h1),
        h2: mergeParagraph(defaults.headings.h2, raw.headings?.h2),
        h3: mergeParagraph(defaults.headings.h3, raw.headings?.h3),
      },
      header: { ...defaults.header, ...headerIn },
      footer: {
        ...defaults.footer,
        ...footerIn,
        pageNumber: { ...defaults.footer.pageNumber, ...asObject(footerIn.pageNumber, {}) },
      },
      references: { ...defaults.references, ...asObject(raw.references, {}) },
    }
  }
  const margin = raw.margin || {}
  const legacyHeading = raw.heading || {}
  const fontSize = typeof raw.fontSize === 'number' ? raw.fontSize : FONT_SIZE_MAP[raw.fontSize]
  const next = clone(defaults)
  next.page.margins = {
    topMm: cmToMm(margin.top, defaults.page.margins.topMm),
    bottomMm: cmToMm(margin.bottom, defaults.page.margins.bottomMm),
    leftMm: cmToMm(margin.left, defaults.page.margins.leftMm),
    rightMm: cmToMm(margin.right, defaults.page.margins.rightMm),
  }
  next.body = mergeParagraph(defaults.body, {
    fontFamilyZh: raw.fontFamily,
    fontSizePt: fontSize,
    lineSpacing: raw.lineHeight,
    firstLineIndentChars: Number.parseFloat(raw.firstLineIndent) || undefined,
  })
  for (const level of ['h1', 'h2', 'h3']) {
    const legacy = legacyHeading[level] || {}
    next.headings[level] = mergeParagraph(defaults.headings[level], {
      fontFamilyZh: legacy.fontFamily,
      fontSizePt: typeof legacy.fontSize === 'number' ? legacy.fontSize : FONT_SIZE_MAP[legacy.fontSize],
      alignment: legacy.align,
      bold: legacy.bold,
    })
  }
  if (typeof raw.header === 'string') {
    next.header.enabled = Boolean(raw.header)
    next.header.text = raw.header
  }
  if (typeof raw.footer === 'string') {
    next.footer.enabled = true
    next.footer.pageNumber.enabled = raw.footer.includes('页码')
    next.footer.pageNumber.alignment = raw.footer.includes('居中') ? 'center' : 'right'
  }
  return next
}

export function normalizeTemplateModel(source = {}, paperType = 'graduation') {
  const structureSource = Array.isArray(source.structure)
    ? source.structure
    : typeof source.structure === 'string'
      ? (() => {
          try {
            const parsed = JSON.parse(source.structure)
            return Array.isArray(parsed) ? parsed : null
          } catch {
            return null
          }
        })()
      : null
  return {
    structure: normalizeStructure(structureSource || createDefaultStructure(paperType)),
    format: normalizeFormat(source.format || {}, paperType),
  }
}

export function serializeTemplateModel(model) {
  return clone({ structure: model.structure, format: model.format })
}

export function validateTemplateModel(model, paperType = 'graduation') {
  const errors = []
  const keys = new Set()
  const visit = (nodes, depth = 1) => {
    if (depth > 3) errors.push('章节层级不能超过三级')
    for (const item of nodes || []) {
      if (!String(item.title || '').trim()) errors.push(`章节 ${item.key || '(未命名)'} 的标题不能为空`)
      if (!String(item.key || '').trim()) errors.push('章节键不能为空')
      else if (keys.has(item.key)) errors.push(`章节键 ${item.key} 重复`)
      else keys.add(item.key)
      if (item.children?.length) visit(item.children, depth + 1)
    }
  }
  visit(model.structure)
  for (const key of REQUIRED_SECTIONS[paperType] || REQUIRED_SECTIONS.graduation) {
    if (!keys.has(key)) errors.push(`缺少固定章节 ${key}`)
  }
  const marginLabels = { topMm: '上页边距', bottomMm: '下页边距', leftMm: '左页边距', rightMm: '右页边距' }
  for (const [key, label] of Object.entries(marginLabels)) {
    const value = Number(model.format?.page?.margins?.[key])
    if (!Number.isFinite(value) || value < 1 || value > 60) errors.push(`${label}必须在 1–60 mm 之间`)
  }
  const bodySize = Number(model.format?.body?.fontSizePt)
  if (!Number.isFinite(bodySize) || bodySize < 6 || bodySize > 72) errors.push('正文字号必须在 6–72 pt 之间')
  return [...new Set(errors)]
}

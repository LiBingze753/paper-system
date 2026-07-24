export function paperTypeOf(paper = {}) {
  return paper.paperType || paper.type || paper.template?.paperType || ''
}

export const FORMAL_COURSE_VERSION = 'swufe-course-2026.1'

const COURSE_METADATA_FIELDS = [
  ['title', '论文题目'],
  ['studentName', '学生姓名'],
  ['collegeName', '学院'],
  ['studentNumber', '学号'],
  ['gradeName', '年级'],
  ['majorName', '专业'],
  ['courseName', '课程名称'],
  ['academicYear', '学年'],
  ['semester', '学期'],
]

const COURSE_EDITABLE_METADATA_FIELDS = [
  'courseName', 'studentNumber', 'gradeName', 'majorName', 'academicYear', 'semester',
]

const COURSE_EDITABLE_METADATA_LABELS = {
  courseName: '课程名称',
  studentNumber: '学号',
  gradeName: '年级',
  majorName: '专业',
  academicYear: '学年',
  semester: '学期',
}

const COURSE_SECTION_LABELS = new Map([
  ['summary_methods', '摘要-实验方法(summary_methods)'],
  ['summary_best_performance', '摘要-最佳成绩(summary_best_performance)'],
  ['summary_word_count', '摘要-字数(summary_word_count)'],
  ['summary_code_lines', '摘要-代码行数(summary_code_lines)'],
  ['report_body', '报告正文(report_body)'],
])

const COURSE_SUMMARY_KEYS = new Set([
  'summary_methods', 'summary_best_performance', 'summary_word_count', 'summary_code_lines',
])

export function isFormalCoursePaper(paper = {}) {
  const version = paper.templateVersion || paper.template?.version || paper.template?.versionNo || ''
  return paperTypeOf(paper) === 'course' && version === FORMAL_COURSE_VERSION
}

export function isFormalCourseTemplate(template = {}) {
  return template.paperType === 'course' && template.currentVersion === FORMAL_COURSE_VERSION
}

export function needsTeacher(paperType) {
  return false
}

export function canEditPaper(paper = {}) {
  return ['draft', 'returned'].includes(String(paper.status || '').toLowerCase())
}

export function canSubmitPaper(paper = {}) {
  return ['course', 'graduation', 'project'].includes(paperTypeOf(paper)) && canEditPaper(paper)
}

export function templateMatches(template = {}, filters = {}) {
  return (!filters.collegeId || Number(template.collegeId) === Number(filters.collegeId))
    && (!filters.paperType || template.paperType === filters.paperType)
    && (!filters.status || template.status === filters.status)
}

export function reviewMessage(item = {}) {
  const result = item.action === 'RETURN'
    ? `退回修改：${item.reason || item.summary || ''}`
    : `批阅通过：${item.summary || ''}`
  return item.comment ? `${result}；教师评语：${item.comment}` : result
}

export const GENERATED_SECTION_KEYS = new Set([
  'cover', 'originality', 'toc', 'body', 'references', 'back_cover',
])

export function isGeneratedSection(chapter = {}, paper = {}) {
  return GENERATED_SECTION_KEYS.has(chapter.sectionKey)
    || (chapter.sectionKey === 'report_summary' && isFormalCoursePaper(paper))
}

export function graduationMetadataIssues(paper = {}) {
  const fields = [
    ['titleEn', '英文题目'], ['majorName', '专业'], ['studentNumber', '学号'],
    ['gradeName', '年级'], ['workType', '论文类型'], ['completionYear', '完成年份'],
    ['completionMonth', '完成月份'],
  ]
  return fields.filter(([key]) => paper[key] == null || String(paper[key]).trim() === '').map(([, label]) => label)
}

export function normalizeCourseMetadata(paper = {}) {
  return Object.fromEntries(COURSE_EDITABLE_METADATA_FIELDS.map((key) => [
    key,
    paper[key] == null ? '' : String(paper[key]).trim(),
  ]))
}

export function courseCreateMetadataIssues(template = {}, paper = {}) {
  if (!isFormalCourseTemplate(template)) return []
  const metadata = normalizeCourseMetadata(paper)
  return COURSE_EDITABLE_METADATA_FIELDS
    .filter((key) => !metadata[key])
    .map((key) => COURSE_EDITABLE_METADATA_LABELS[key])
}

export function courseMetadataIssues(paper = {}) {
  if (!isFormalCoursePaper(paper)) return []
  return COURSE_METADATA_FIELDS
    .filter(([key]) => paper[key] == null || String(paper[key]).trim() === '')
    .map(([, label]) => label)
}

function parsedRichContent(contentJson) {
  if (contentJson == null || contentJson === '') return null
  if (typeof contentJson === 'object') return contentJson
  try {
    const parsed = JSON.parse(String(contentJson))
    return parsed && typeof parsed === 'object' ? parsed : null
  } catch {
    return null
  }
}

function richNodeText(node) {
  if (Array.isArray(node)) return node.map(richNodeText).join('')
  if (!node || typeof node !== 'object') return ''
  if (node.type === 'text') return typeof node.text === 'string' ? node.text : ''
  if (node.type === 'citation') return node.attrs?.referenceId ? `[${node.attrs.referenceId}]` : ''
  if (node.type === 'image' || node.type === 'table') {
    return `${node.attrs?.caption || ''}${richNodeText(node.content)}`
  }
  return richNodeText(node.content)
}

function summaryContainsOnlyTextBlocks(contentJson) {
  const document = parsedRichContent(contentJson)
  if (!document || document.type !== 'doc' || !Array.isArray(document.content)) return false
  return document.content.every((block) => {
    if (!['paragraph', 'heading'].includes(block?.type)) return false
    return (block.content || []).every((inline) => ['text', 'citation', 'hardBreak'].includes(inline?.type))
  })
}

export function coursePaperIssues(paper = {}, chapters = []) {
  if (!isFormalCoursePaper(paper)) return []
  const issues = courseMetadataIssues(paper)
  const byKey = new Map((chapters || [])
    .filter((chapter) => chapter?.editable !== false && COURSE_SECTION_LABELS.has(chapter?.sectionKey))
    .map((chapter) => [chapter.sectionKey, chapter]))

  for (const [key, label] of COURSE_SECTION_LABELS) {
    const chapter = byKey.get(key)
    if (!richNodeText(parsedRichContent(chapter?.contentJson)).trim()) issues.push(label)
  }
  for (const key of COURSE_SUMMARY_KEYS) {
    const chapter = byKey.get(key)
    if (chapter && richNodeText(parsedRichContent(chapter.contentJson)).trim()
      && !summaryContainsOnlyTextBlocks(chapter.contentJson)) {
      issues.push(`${COURSE_SECTION_LABELS.get(key)}仅支持文本`)
    }
  }
  return issues
}

export const PAPER_TYPE_LABELS = {
  course: '课程论文',
  graduation: '毕业论文',
  project: '项目论文',
}

export const PAPER_STATUS_LABELS = {
  draft: '草稿',
  editing: '编辑中',
  submitted: '已提交',
  reviewing: '批阅中',
  returned: '已退回',
  completed: '已通过',
}

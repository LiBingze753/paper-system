/** 模板结构/格式默认样例（对齐西南财经大学课程论文封面模板要求） */

export const DEMO_USERS = [
  { username: 'admin', password: 'admin123', name: '系统管理员', role: 'admin', collegeId: null },
  { username: 'student', password: 'stu123', name: '学生', role: 'student', collegeId: 1 },
  { username: 'teacher', password: 'tea123', name: '教师', role: 'teacher', collegeId: 1 },
]

export const PAPER_TYPES = [
  { value: 'graduation', label: '毕业论文' },
  { value: 'course', label: '课程论文' },
  { value: 'project', label: '项目设计论文' },
]

/** 西财正式课程论文 swufe-course-2026.1 排版 */
export const SWUFE_COURSE_FORMAT = {
  page: {
    size: 'A4',
    margins: { topMm: 20, bottomMm: 4.3, leftMm: 31.7, rightMm: 31.7 },
    headerDistanceMm: 15,
    footerDistanceMm: 15,
    differentFirstPage: false,
  },
  body: {
    fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 12, bold: false,
    alignment: 'justify', lineSpacing: 1.5, firstLineIndentChars: 0, spaceBeforePt: 4, spaceAfterPt: 4,
  },
  headings: {
    h1: { fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 16, bold: true, alignment: 'left', lineSpacing: 1.5, firstLineIndentChars: 0, spaceBeforePt: 6, spaceAfterPt: 6 },
    h2: { fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 14, bold: true, alignment: 'left', lineSpacing: 1.5, firstLineIndentChars: 0, spaceBeforePt: 10, spaceAfterPt: 4 },
    h3: { fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 12, bold: true, alignment: 'left', lineSpacing: 1, firstLineIndentChars: 0, spaceBeforePt: 0, spaceAfterPt: 0 },
  },
  header: { enabled: false, text: '', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 9, alignment: 'center' },
  footer: {
    enabled: false, text: '', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 9,
    alignment: 'center', pageNumber: { enabled: false, format: 'decimal', startAt: 1, alignment: 'center' },
  },
  references: { style: 'GB/T 7714-2015', fontFamilyZh: '宋体', fontFamilyEn: 'Times New Roman', fontSizePt: 10.5, lineSpacing: 1.5, hangingIndentChars: 2 },
}

export const DEFAULT_FORMAT = {
  fontFamily: '宋体',
  fontSize: '小四',
  lineHeight: 1.5,
  firstLineIndent: '2em',
  margin: { top: '2.54cm', bottom: '2.54cm', left: '3.17cm', right: '3.17cm' },
  header: '计算机与人工智能学院本科生毕业论文',
  footer: '页码居中',
  heading: {
    h1: { fontFamily: '黑体', fontSize: '三号', align: 'center', bold: true },
    h2: { fontFamily: '黑体', fontSize: '四号', bold: true },
    h3: { fontFamily: '黑体', fontSize: '小四', bold: true },
  },
}

/** 毕业论文默认章节树 */
export function buildGraduationStructure() {
  return [
    { key: 'cover', title: '封面', required: true, editable: false, maxLevel: 1 },
    { key: 'originality', title: '原创性声明', required: true, editable: true, maxLevel: 1 },
    { key: 'abstract_zh', title: '中文摘要', required: true, editable: true, maxLevel: 1 },
    { key: 'keywords_zh', title: '中文关键词', required: true, editable: true, maxLevel: 1 },
    { key: 'abstract_en', title: '英文摘要', required: true, editable: true, maxLevel: 1 },
    { key: 'keywords_en', title: '英文关键词', required: true, editable: true, maxLevel: 1 },
    {
      key: 'body',
      title: '正文',
      required: true,
      editable: true,
      maxLevel: 3,
      children: [
        { key: 'ch1', title: '第1章 绪论', required: true, editable: true, maxLevel: 3 },
        { key: 'ch2', title: '第2章 相关技术', required: true, editable: true, maxLevel: 3 },
        { key: 'ch3', title: '第3章 系统设计', required: true, editable: true, maxLevel: 3 },
        { key: 'ch4', title: '第4章 系统实现', required: true, editable: true, maxLevel: 3 },
        { key: 'ch5', title: '第5章 总结与展望', required: true, editable: true, maxLevel: 3 },
      ],
    },
    { key: 'references', title: '参考文献', required: true, editable: true, maxLevel: 1 },
    { key: 'appendix', title: '附录', required: false, editable: true, maxLevel: 2 },
    { key: 'ack', title: '致谢', required: true, editable: true, maxLevel: 1 },
  ]
}

/** 西财正式课程论文 swufe-course-2026.1 结构。 */
export function buildCourseStructure() {
  return [
    { key: 'cover', title: '封面', required: true, editable: false, maxLevel: 1 },
    {
      key: 'report_summary',
      title: '报告摘要',
      required: true,
      editable: false,
      maxLevel: 1,
      children: [
        { key: 'summary_methods', title: '主要模型方法', required: true, editable: true, maxLevel: 1 },
        { key: 'summary_best_performance', title: '模型的最佳性能', required: true, editable: true, maxLevel: 1 },
        { key: 'summary_word_count', title: '报告总字数', required: true, editable: true, maxLevel: 1 },
        { key: 'summary_code_lines', title: '代码行数', required: true, editable: true, maxLevel: 1 },
      ],
    },
    {
      key: 'body',
      title: '报告正文',
      required: true,
      editable: false,
      maxLevel: 1,
      children: [
        {
          key: 'report_body',
          title: '报告正文（标题与内容由学生自行确定）',
          required: true,
          editable: true,
          maxLevel: 3,
        },
      ],
    },
    { key: 'references', title: '参考文献', required: false, editable: false, maxLevel: 1 },
  ]
}

export const SEED_COLLEGES = [
  { id: 1, name: '计算机与人工智能学院', code: 'CS', status: 'enabled' },
  { id: 2, name: '软件学院', code: 'SE', status: 'enabled' },
  { id: 3, name: '人工智能学院', code: 'AI', status: 'disabled' },
]

export const SEED_TEMPLATES = [
  {
    id: 1,
    name: '计算机与人工智能学院毕业论文模板',
    collegeId: 1,
    paperType: 'graduation',
    status: 'enabled',
    currentVersion: '1.0.0',
    versions: [
      {
        version: '1.0.0',
        publishedAt: '2026-07-14T10:00:00+08:00',
        structure: buildGraduationStructure(),
        format: {
          ...DEFAULT_FORMAT,
          header: '计算机与人工智能学院本科生毕业论文',
        },
      },
    ],
  },
  {
    id: 2,
    name: '西南财经大学课程论文模板',
    collegeId: 1,
    paperType: 'course',
    status: 'enabled',
    currentVersion: 'swufe-course-2026.1',
    versions: [
      {
        version: 'swufe-course-2026.1',
        publishedAt: '2026-07-23T10:00:00+08:00',
        structure: buildCourseStructure(),
        format: { ...SWUFE_COURSE_FORMAT },
      },
    ],
  },
]

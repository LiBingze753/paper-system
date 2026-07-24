import { describe, expect, it } from 'vitest'
import {
  createDefaultFormat,
  createDefaultStructure,
  normalizeTemplateModel,
  serializeTemplateModel,
  validateTemplateModel,
} from './templateModel'

describe('templateModel', () => {
  it('creates all fixed sections required by each paper type', () => {
    expect(createDefaultStructure('course').map((node) => node.key))
      .toEqual(['cover', 'report_summary', 'body', 'references'])
    expect(createDefaultStructure('graduation').map((node) => node.key))
      .toEqual(expect.arrayContaining([
        'cover', 'originality', 'abstract_zh', 'keywords_zh', 'abstract_en',
        'keywords_en', 'body', 'references', 'appendix',
      ]))
    expect(createDefaultStructure('project').map((node) => node.key))
      .toEqual(expect.arrayContaining(['cover', 'body', 'references', 'appendix']))
  })

  it('creates the exact formal course hierarchy and format', () => {
    const structure = createDefaultStructure('course')
    expect(structure).toEqual([
      { key: 'cover', title: '封面', required: true, editable: false, maxLevel: 1 },
      {
        key: 'report_summary', title: '报告摘要', required: true, editable: false, maxLevel: 1,
        children: [
          { key: 'summary_methods', title: '主要模型方法', required: true, editable: true, maxLevel: 1 },
          { key: 'summary_best_performance', title: '模型的最佳性能', required: true, editable: true, maxLevel: 1 },
          { key: 'summary_word_count', title: '报告总字数', required: true, editable: true, maxLevel: 1 },
          { key: 'summary_code_lines', title: '代码行数', required: true, editable: true, maxLevel: 1 },
        ],
      },
      {
        key: 'body', title: '报告正文', required: true, editable: false, maxLevel: 1,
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
    ])
    expect(JSON.stringify(structure)).not.toMatch(
      /course_purpose|model_principles|analysis_process|course_summary/,
    )

    expect(createDefaultFormat('course')).toMatchObject({
      page: {
        size: 'A4',
        margins: { topMm: 20, bottomMm: 4.3, leftMm: 31.7, rightMm: 31.7 },
        differentFirstPage: false,
      },
      body: {
        fontFamilyZh: '宋体', fontSizePt: 12, alignment: 'justify',
        lineSpacing: 1.5, firstLineIndentChars: 0, spaceBeforePt: 4, spaceAfterPt: 4,
      },
      headings: {
        h1: { fontSizePt: 16, lineSpacing: 1.5, spaceBeforePt: 6, spaceAfterPt: 6 },
        h2: { fontSizePt: 14, lineSpacing: 1.5, spaceBeforePt: 10, spaceAfterPt: 4 },
        h3: { fontSizePt: 12, lineSpacing: 1, spaceBeforePt: 0, spaceAfterPt: 0 },
      },
      header: { enabled: false, text: '' },
      footer: { enabled: false, pageNumber: { enabled: false } },
      references: { fontSizePt: 10.5, lineSpacing: 1.5 },
    })
  })

  it('normalizes null pageNumber without throwing', () => {
    const model = normalizeTemplateModel({
      structure: createDefaultStructure('course'),
      format: {
        page: { size: 'A4', margins: { topMm: 25, bottomMm: 25, leftMm: 25, rightMm: 25 } },
        body: { fontFamilyZh: '宋体', fontSizePt: 12 },
        footer: { enabled: true, text: '', pageNumber: null },
      },
    }, 'course')
    expect(model.format.footer.pageNumber).toMatchObject({ enabled: false, format: 'decimal' })
  })


  it('normalizes legacy flat formats into the canonical visual form', () => {
    const model = normalizeTemplateModel({
      structure: [{ key: 'body', title: '正文' }],
      format: {
        fontFamily: '仿宋',
        fontSize: '小四',
        lineHeight: 1.75,
        firstLineIndent: '2em',
        margin: { top: '2.5cm', bottom: '2.5cm', left: '3cm', right: '3cm' },
        header: '学院论文',
        footer: '页码居中',
      },
    }, 'course')

    expect(model.structure[0]).toMatchObject({ required: false, editable: true, maxLevel: 3 })
    expect(model.format.page.margins).toEqual({ topMm: 25, bottomMm: 25, leftMm: 30, rightMm: 30 })
    expect(model.format.body).toMatchObject({ fontFamilyZh: '仿宋', fontSizePt: 12, lineSpacing: 1.75 })
    expect(model.format.header).toMatchObject({ enabled: true, text: '学院论文' })
    expect(model.format.footer.pageNumber).toMatchObject({ enabled: true, alignment: 'center' })
  })

  it('serializes a detached copy and reports actionable validation errors', () => {
    const structure = createDefaultStructure('course')
    structure.push({ ...structure[0], title: '' })
    const format = createDefaultFormat()
    format.page.margins.leftMm = 100

    const errors = validateTemplateModel({ structure, format }, 'course')
    expect(errors).toEqual(expect.arrayContaining([
      expect.stringContaining('重复'),
      expect.stringContaining('标题'),
      expect.stringContaining('左页边距'),
    ]))

    const serialized = serializeTemplateModel({ structure, format })
    structure[0].title = 'changed later'
    expect(serialized.structure[0].title).not.toBe('changed later')
  })

  it('accepts the global 1 mm margin floor and rejects smaller margins', () => {
    const model = normalizeTemplateModel({}, 'course')
    model.format.page.margins.bottomMm = 1
    expect(validateTemplateModel(model, 'course')).toEqual([])

    model.format.page.margins.bottomMm = 0.9
    expect(validateTemplateModel(model, 'course')).toEqual(
      expect.arrayContaining([expect.stringContaining('下页边距')]),
    )
  })
})

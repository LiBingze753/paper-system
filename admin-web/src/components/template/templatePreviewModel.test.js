import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { createDefaultFormat, createDefaultStructure } from './templateModel'
import { buildTemplatePageStyle, isFormalCoursePreview } from './templatePreviewModel'

describe('templatePreviewModel', () => {
  it('routes only the complete formal course structure to the course preview', () => {
    const courseStructure = createDefaultStructure('course')

    expect(isFormalCoursePreview('course', courseStructure, 'swufe-course-2026.1')).toBe(true)
    expect(isFormalCoursePreview('course', courseStructure, '1.0.0')).toBe(false)
    expect(isFormalCoursePreview('graduation', courseStructure, 'swufe-course-2026.1')).toBe(false)
    expect(isFormalCoursePreview(
      'course',
      courseStructure.filter((node) => node.key !== 'report_summary'),
      'swufe-course-2026.1',
    ))
      .toBe(false)
  })

  it('uses physical document units for page geometry and typography', () => {
    expect(buildTemplatePageStyle(createDefaultFormat('course'))).toMatchObject({
      width: '210mm',
      minHeight: '297mm',
      padding: '20mm 31.7mm 4.3mm 31.7mm',
      fontSize: '12pt',
      lineHeight: 1.5,
    })
  })

  it('keeps the formal course cover and report body on separate complete A4 sheets', () => {
    const source = readFileSync(new URL('./TemplatePreview.vue', import.meta.url), 'utf8')

    expect(source).toContain('course-cover-page')
    expect(source).toContain('course-content-page')
    expect(source).toContain('course-watermark')
    expect(source).toContain('course-review-box')
    expect(source).toContain('报告摘要')
    expect(source).toContain('报告正文')
    expect(source).toContain('一级标题示例')
    expect(source).toContain('二级标题示例')
    expect(source).toContain('三级标题示例')
    expect(source).not.toContain('一、课程设计目的介绍')
    expect(source).not.toContain('二、选用的机器学习模型原理性介绍')
    expect(source).not.toContain('三、模型构建和数据分析过程')
    expect(source).not.toContain('四、课程设计总结')
    for (const label of ['题目', '课程名称', '学生学号', '学生姓名', '学院', '年级专业', '学年学期']) {
      expect(source).toContain(label)
    }
  })

  it('tells course-paper students that heading names and content are self-defined', () => {
    const source = readFileSync(new URL('../../views/PaperEditorView.vue', import.meta.url), 'utf8')

    expect(source).toContain('标题名称、标题数量与正文内容均由学生自行确定')
    expect(source).toContain('一级标题、二级标题、三级标题')
  })
})

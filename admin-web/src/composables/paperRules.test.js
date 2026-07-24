import { describe, expect, it } from 'vitest'
import {
  canEditPaper,
  canSubmitPaper,
  courseCreateMetadataIssues,
  coursePaperIssues,
  graduationMetadataIssues,
  isFormalCoursePaper,
  isGeneratedSection,
  needsTeacher,
  normalizeCourseMetadata,
  reviewMessage,
  templateMatches,
} from './paperRules'

const richText = (text, type = 'paragraph') => JSON.stringify({
  type: 'doc',
  content: [{ type, ...(type === 'heading' ? { attrs: { level: 1 } } : {}), content: [{ type: 'text', text }] }],
})

function completeCoursePaper(overrides = {}) {
  return {
    paperType: 'course',
    templateVersion: 'swufe-course-2026.1',
    title: '课程设计报告',
    studentName: '张三',
    collegeName: '计算机与人工智能学院',
    studentNumber: '42411155',
    gradeName: '2024级',
    majorName: '计算机科学与技术',
    courseName: '机器学习',
    academicYear: '2025-2026',
    semester: '第二学期',
    ...overrides,
  }
}

function completeCourseChapters() {
  return [
    'summary_methods', 'summary_best_performance', 'summary_word_count', 'summary_code_lines',
    'report_body',
  ].map((sectionKey) => ({ sectionKey, editable: true, contentJson: richText(sectionKey) }))
}

describe('论文类型与状态规则', () => {
  it('三类论文创建草稿时教师均为可选', () => {
    expect(needsTeacher('course')).toBe(false)
    expect(needsTeacher('graduation')).toBe(false)
    expect(needsTeacher('project')).toBe(false)
  })

  it('仅草稿或退回状态可继续编辑', () => {
    expect(canEditPaper({ status: 'draft' })).toBe(true)
    expect(canEditPaper({ status: 'returned' })).toBe(true)
    expect(canEditPaper({ status: 'editing' })).toBe(false)
    expect(canEditPaper({ status: 'submitted' })).toBe(false)
    expect(canEditPaper({ status: 'approved' })).toBe(false)
  })

  it('三类论文在可编辑状态均显示提交批阅入口', () => {
    expect(canSubmitPaper({ paperType: 'course', status: 'draft' })).toBe(true)
    expect(canSubmitPaper({ paperType: 'graduation', status: 'draft' })).toBe(true)
    expect(canSubmitPaper({ paperType: 'project', status: 'returned' })).toBe(true)
  })

  it('学生历史同时显示退回原因和教师评语', () => {
    expect(reviewMessage({ action: 'RETURN', reason: '论证不充分', comment: '补充实验数据' }))
      .toContain('补充实验数据')
  })

  it('模板按学院、论文类型和启用状态组合筛选', () => {
    const template = { collegeId: 2, paperType: 'course', status: 'enabled' }
    expect(templateMatches(template, { collegeId: 2, paperType: 'course', status: 'enabled' })).toBe(true)
    expect(templateMatches(template, { collegeId: 3 })).toBe(false)
    expect(templateMatches(template, { paperType: 'graduation' })).toBe(false)
  })

  it('识别自动生成页面并检查毕业论文封面字段', () => {
    expect(isGeneratedSection({ sectionKey: 'toc' })).toBe(true)
    expect(isGeneratedSection({ sectionKey: 'abstract_zh' })).toBe(false)
    expect(graduationMetadataIssues({
      titleEn: '', majorName: '计算机科学', studentNumber: '', gradeName: '2023',
      workType: 'THESIS', completionYear: 2026, completionMonth: 7,
    })).toEqual(['英文题目', '学号'])
  })

  it('仅为精确课程模板版本启用正式课程论文规则', () => {
    const formalCourse = { paperType: 'course', templateVersion: 'swufe-course-2026.1' }
    expect(isFormalCoursePaper(formalCourse)).toBe(true)
    expect(isFormalCoursePaper({ paperType: 'course', templateVersion: 'swufe-course-2026.0' })).toBe(false)
    expect(isFormalCoursePaper({ paperType: 'graduation', templateVersion: 'swufe-course-2026.1' })).toBe(false)
    expect(isGeneratedSection({ sectionKey: 'report_summary' }, formalCourse)).toBe(true)
    expect(isGeneratedSection({ sectionKey: 'body' }, formalCourse)).toBe(true)
  })

  it('仅正式课程模板在创建时要求课程封面元数据', () => {
    const blankMetadata = {
      courseName: '', studentNumber: '', gradeName: '',
      majorName: '', academicYear: '', semester: '',
    }
    expect(courseCreateMetadataIssues({
      paperType: 'course',
      currentVersion: 'swufe-course-2026.1',
    }, blankMetadata)).toEqual(['课程名称', '学号', '年级', '专业', '学年', '学期'])
    expect(courseCreateMetadataIssues({
      paperType: 'course',
      currentVersion: '2.0.0',
    }, blankMetadata)).toEqual([])
    expect(courseCreateMetadataIssues({
      paperType: 'project',
      currentVersion: 'swufe-course-2026.1',
    }, blankMetadata)).toEqual([])
  })

  it('同名报告摘要仅在正式课程论文中是生成章节', () => {
    const chapter = { sectionKey: 'report_summary', editable: true }
    expect(isGeneratedSection(chapter, {
      paperType: 'course',
      templateVersion: 'swufe-course-2026.1',
    })).toBe(true)
    expect(isGeneratedSection(chapter, {
      paperType: 'course',
      templateVersion: '2.0.0',
    })).toBe(false)
    expect(isGeneratedSection(chapter, {
      paperType: 'project',
      templateVersion: 'swufe-course-2026.1',
    })).toBe(false)
    expect(isGeneratedSection(chapter, {
      paperType: 'graduation',
      templateVersion: 'swufe-course-2026.1',
    })).toBe(false)
  })

  it('规范化课程封面字段并报告九项元数据缺失', () => {
    expect(normalizeCourseMetadata({
      courseName: ' 机器学习 ', studentNumber: ' 42411155 ', gradeName: ' 2024级 ',
      majorName: ' 计算机科学与技术 ', academicYear: ' 2025-2026 ', semester: ' 第二学期 ',
    })).toEqual({
      courseName: '机器学习',
      studentNumber: '42411155',
      gradeName: '2024级',
      majorName: '计算机科学与技术',
      academicYear: '2025-2026',
      semester: '第二学期',
    })

    const issues = coursePaperIssues(completeCoursePaper({
      title: '', studentName: '', collegeName: '', studentNumber: '', gradeName: '',
      majorName: '', courseName: '', academicYear: '', semester: '',
    }), completeCourseChapters())
    expect(issues).toEqual([
      '论文题目', '学生姓名', '学院', '学号', '年级', '专业', '课程名称', '学年', '学期',
    ])
  })

  it('递归读取富文本并只要求摘要四项与学生自定正文有可见文字', () => {
    const chapters = completeCourseChapters()
    chapters[4].contentJson = JSON.stringify({
      type: 'doc',
      content: [{ type: 'bulletList', content: [{ type: 'listItem', content: [
        { type: 'paragraph', content: [{ type: 'text', text: '嵌套列表文字' }] },
      ] }] }],
    })
    expect(coursePaperIssues(completeCoursePaper(), chapters)).toEqual([])

    chapters[0].contentJson = JSON.stringify({
      type: 'doc',
      content: [{ type: 'paragraph', content: [{ type: 'text', text: '   ' }] }],
    })
    chapters[1].contentJson = JSON.stringify({ type: 'doc', content: [{ type: 'paragraph' }] })
    expect(coursePaperIssues(completeCoursePaper(), chapters)).toEqual([
      '摘要-实验方法(summary_methods)',
      '摘要-最佳成绩(summary_best_performance)',
    ])
  })

  it('正式课程摘要拒绝嵌套的图片、表格和列表块', () => {
    const chapters = completeCourseChapters()
    chapters[0].contentJson = JSON.stringify({
      type: 'doc',
      content: [{ type: 'paragraph', content: [
        { type: 'text', text: '已有文字' },
        { type: 'image', attrs: { resourceId: 9, caption: '图片' } },
      ] }],
    })
    chapters[1].contentJson = JSON.stringify({
      type: 'doc',
      content: [{ type: 'bulletList', content: [{ type: 'listItem', content: [
        { type: 'paragraph', content: [{ type: 'text', text: '列表文字' }] },
      ] }] }],
    })

    expect(coursePaperIssues(completeCoursePaper(), chapters)).toEqual([
      '摘要-实验方法(summary_methods)仅支持文本',
      '摘要-最佳成绩(summary_best_performance)仅支持文本',
    ])
  })

  it('旧课程模板不应用正式课程完整性规则', () => {
    expect(coursePaperIssues(
      { paperType: 'course', templateVersion: '2.0.0' },
      [],
    )).toEqual([])
  })
})

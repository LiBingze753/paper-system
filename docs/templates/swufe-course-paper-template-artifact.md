# SWUFE Course Paper Template Artifact

Date: 2026-07-23  
Status: authoritative extraction baseline

## Source identity

- Source: `C:/Users/34955/Downloads/42411155_李秉泽_期末课程设计.docx`
- Retained working copy: `C:/tmp/codex-course-template-20260723/course-paper-reference.docx`
- Source SHA-256: `05C00C676B23E1220771505D199ED291BADE5015600B8776BB16620B44AF23C1`
- Word-compatible renderer page count: 10
- Rendered audit pages: `C:/tmp/codex-course-template-20260723/reference-word-render/page-01.png` through `page-10.png`
- Embedded course-logo SHA-256: `880D16654C3714BE0124E6F454C8D4509080922E3E11C06D5E83CB6C5AB4A3B1`

The uploaded DOCX is the visual and structural authority for course papers. The earlier SWUFE undergraduate thesis specification remains the authority for graduation papers; these two contracts must not share a renderer branch when their rules conflict.

## Package audit

- One A4 portrait section.
- 293 paragraphs, 6 tables, 10 inline images and 5 floating shapes.
- No header, footer, page number, TOC field, footnote, endnote or content control.
- The five floating shapes are one cover watermark and four cover underline shapes.
- The reference logo is a JPEG rendered grayscale behind text with approximate Word properties: width 198 pt, height 194.5 pt, brightness 0.74, contrast 0.33, color type grayscale and behind-text wrapping.

## Page geometry

| Property | Authoritative value |
| --- | --- |
| Paper | A4, portrait |
| Width | 210 mm |
| Height | 297 mm |
| Top margin | 20.0 mm (`1134` twips) |
| Left margin | 31.7 mm (`1797` twips) |
| Right margin | 31.7 mm (`1797` twips) |
| Bottom margin | 4.3 mm (`244` twips) |
| Mirrored margins | No |
| Header/footer distance | Not applicable; no header/footer content |

The system format validator must accept a 4.3 mm bottom margin. Its global numeric minimum is therefore 1 mm; the built-in course template still fixes the exact value above.

## Cover anatomy

Page 1 contains, in order:

1. A centered grayscale SWUFE round watermark behind the title block.
2. `西南财经大学`, centered, 华文新魏 36 pt.
3. English SWUFE wordmark, centered, Brush Script MT 22 pt.
4. `课程设计报告`, centered, 黑体 36 pt bold.
5. Seven labeled, underlined values in 华文仿宋 16 pt bold:
   - `题目`
   - `课程名称`, displayed with Chinese book-title marks
   - `学生学号`
   - `学生姓名`
   - `学院`
   - `年级专业`
   - `学年学期`
6. A full-width review table containing `评语`, `得分`, `评阅教师签字` and year/month placeholders.

There is no teacher field in the metadata block. The review table is intentionally left blank for offline marking.

### Semantic slots

| Cover label | System source |
| --- | --- |
| 题目 | `paper.title` |
| 课程名称 | `paper.courseName`, wrapped as `《…》` exactly once |
| 学生学号 | `paper.studentNumber` |
| 学生姓名 | owning user name |
| 学院 | owning user's college name |
| 年级专业 | normalized concatenation of `gradeName` and `majorName` |
| 学年学期 | normalized concatenation of `academicYear` and `semester` |

## Report summary and body

Page 2 starts with centered `报告摘要`, 宋体 16 pt bold, followed by a four-row, two-column full-grid summary table:

- `主要模型方法` → `summary_methods`
- `模型的最佳性能` → `summary_best_performance`
- `报告总字数` → `summary_word_count`
- `代码行数` → `summary_code_lines`

It then renders centered `报告正文`, 宋体 16 pt bold, followed by four fixed top-level sections:

1. `一、课程设计目的介绍` → `course_purpose`
2. `二、选用的机器学习模型原理性介绍` → `model_principles`
3. `三、模型构建和数据分析过程` → `analysis_process`
4. `四、课程设计总结` → `course_summary`

An optional `references` section may follow only when structured references exist. The uploaded sample does not contain an empty references placeholder, so an empty references collection must emit no heading or page.

## Typography and content rules

| Element | Font | Size | Paragraph rules |
| --- | --- | --- | --- |
| Report labels | 宋体, bold | 16 pt | Centered |
| Level 1 heading | 宋体, bold | 16 pt | Exact 24 pt line height; 6 pt before/after |
| Level 2 heading | 宋体, bold | 14 pt | Exact 21 pt line height; 10 pt before, 4 pt after |
| Level 3 heading | 宋体, bold | 12 pt | Compact/single line spacing |
| Body | 宋体 | 12 pt | Justified; exact 18 pt; 4 pt before/after; no first-line indent |
| Bullet | 宋体 | 12 pt | 42.5 pt left, 18 pt hanging; 2 pt before/after |
| Figure/table caption | 宋体, italic | 10.5 pt | Centered; 2 pt before, 12 pt after |
| Table body | 宋体 | 10 pt | Centered or justified according to cell content |

Figures are normally centered and 396 pt (5.5 in) wide. Data tables use borderless bodies with a light blue-gray header fill; the report-summary table is the full-grid exception.

## System representation

The built-in immutable course template version is `swufe-course-2026.1`. New course papers freeze this version at creation time.

Structure:

- `cover` — generated, not rich-text editable
- `report_summary` — generated container
  - `summary_methods` — editable
  - `summary_best_performance` — editable
  - `summary_word_count` — editable
  - `summary_code_lines` — editable
- `body` — generated container
  - `course_purpose` — editable
  - `model_principles` — editable
  - `analysis_process` — editable
  - `course_summary` — editable
- `references` — generated from structured references and omitted when empty

## Rendering strategy

DOCX uses a hybrid renderer:

- A sanitized one-page shell derived from the uploaded page 1 preserves the watermark, underline shapes, review table and exact cover typography.
- Only explicit placeholder tokens remain in the shell.
- The renderer replaces those tokens with current paper metadata and appends the programmatically generated report-summary and semantic body.

Web preview and PDF use one semantic XHTML renderer with the extracted course logo and the authoritative measurements above. This avoids hard-coding the sample's ten pages while keeping online editing, preview, DOCX and PDF tied to the same semantic paper model.

## Fidelity gates

A course export is acceptable only when all of the following hold:

1. DOCX contains one A4 portrait section with the exact page margins.
2. DOCX has no header, footer or PAGE field.
3. The cover contains the course watermark, seven populated metadata values and the complete review table.
4. `报告摘要` and its four-row table appear exactly once.
5. `报告正文` and the four fixed top-level sections appear exactly once and in order.
6. Generated containers (`cover`, `report_summary`, `body`, `references`) never appear as duplicate user-facing headings.
7. Body, heading and caption styles carry the authoritative fonts, sizes, spacing and indentation.
8. An empty reference collection emits no references heading.
9. XHTML/PDF preserve the same order and measurements, and extracted PDF Chinese text is readable.
10. Graduation-paper exports remain byte-structure compatible with their existing formal acceptance tests.
11. Source, exported DOCX and exported PDF are rendered to pages and visually compared before release.


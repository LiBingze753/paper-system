# Course Template Preview Fidelity Design

Date: 2026-07-23  
Status: approved by the user's instruction to apply the recommended implementation without further questions

## Problem

The administrator template preview uses one generic mock paper for every paper
type. It does not receive `paperType`, converts millimetre values to pixels,
places the cover and sample body inside one A4 container, and shows only three
generic metadata fields. Consequently the built-in course-paper preview cannot
match the uploaded course-design DOCX even though the formal DOCX/PDF renderer
already does.

The uploaded DOCX and
`docs/templates/swufe-course-paper-template-artifact.md` remain the visual
authority.

## Chosen approach

Route the built-in formal course structure to a dedicated, semantic Vue preview.
The component renders two real A4 sheets:

1. A course cover with the grayscale SWUFE watermark, Chinese and English
   wordmarks, `课程设计报告`, seven underlined metadata rows, and the complete
   offline review box.
2. A sample content sheet beginning with `报告摘要`, the four-row summary table,
   `报告正文`, representative headings, body text, and a course-style data table.

`graduation`, `project`, and non-formal custom templates retain the generic
preview. Both branches use CSS `mm` and `pt` units rather than treating
document measurements as screen pixels.

## Routing contract

`TemplatePreview` receives `paperType` explicitly from the detail and edit
views. A preview is formal course only when:

- `paperType === "course"`; and
- the selected template version is exactly `swufe-course-2026.1`, matching the
  DOCX/XHTML export routing contract; and
- the flattened structure contains `cover`, `report_summary`,
  `summary_methods`, `summary_best_performance`, `summary_word_count`,
  `summary_code_lines`, `body`, `course_purpose`, `model_principles`,
  `analysis_process`, `course_summary`, and `references`.

This prevents an unrelated custom course template, including one created from
the default course structure at version `1.0.0`, from silently adopting the
built-in cover.

## Geometry and typography

- A4 portrait: `210mm × 297mm`.
- Page margins: use the normalized template values, with the built-in course
  values fixed at `20mm 31.7mm 4.3mm 31.7mm`.
- Course cover type scale follows the extracted Word contract:
  36pt Chinese wordmark, 22pt English wordmark, 36pt report name, and 16pt
  metadata.
- The watermark is the existing extracted course-logo asset, displayed
  grayscale with low opacity behind text.
- Every page is an independent white sheet in a vertically stacked preview,
  so cover content can never flow into the body sheet.

## Verification

- A unit test must fail before implementation when formal course routing and
  `mm`/`pt` geometry are absent.
- Frontend tests and production build must pass.
- The local detail page must show two separate A4 sheets and the complete
  course cover.
- A browser screenshot must be compared with the retained Word render
  `C:/tmp/codex-course-template-20260723/reference-word-render/page-01.png`.
- Existing course paper online preview and DOCX/PDF smoke tests must continue
  to pass.


# SWUFE Course Paper Online Editing and Export Design

Date: 2026-07-23  
Status: approved by the user's instruction to apply the recommended implementation without further questions

## Goal

Make the uploaded course-design report a first-class course-paper template while preserving the existing formal SWUFE graduation-thesis workflow. A user must be able to create, edit, preview and export a regular course paper from one semantic document model, with DOCX and PDF outputs that follow the uploaded sample.

The authoritative measurements, source hash, slots and fidelity gates are recorded in `docs/templates/swufe-course-paper-template-artifact.md`.

## Chosen approach

Use semantic dual-template routing:

- `graduation` continues through the existing formal graduation renderers.
- `course` receives dedicated course DOCX and XHTML branches.
- `project` remains on the backward-compatible generic renderer.

Course DOCX uses a sanitized one-page cover shell derived from the uploaded document, followed by programmatically generated semantic content. Web/PDF recreate the same layout in XHTML/CSS. This preserves special cover shapes without storing the sample's body text or coupling the editor to ten fixed pages.

Rejected alternatives:

- Updating only template JSON cannot reproduce the special cover, no-header/no-page-number contract or summary table, and leaves duplicate generic container output.
- Filling the complete uploaded ten-page document would hard-code another student's content and prevent flexible online editing.
- Using one generic renderer for graduation and course papers would force mutually incompatible page, header, title and pagination rules into conditional style fragments.

## Data contract

Add optional course metadata to `paper_paper`:

- `course_name VARCHAR(200)`
- `academic_year VARCHAR(32)`
- `semester VARCHAR(16)`

Reuse existing paper/user data for title, student number, student name, college, grade and major. The new fields flow through create/update requests, entity persistence, snapshots, detail maps and `PaperDocumentModel.PaperInfo`.

All new columns remain nullable so existing papers and API clients continue to work.

## Template versioning and migration

Flyway V6 publishes immutable template version `swufe-course-2026.1` for every current built-in course template and updates only those templates' `current_version_id`. It must not update graduation or project templates.

New course papers freeze the new version when created. Existing papers retain their already frozen versions and remain renderable through the legacy generic path when their template structure is not the formal course structure.

The initialized course template and V6's serialized structure/format must be equivalent. Required generated containers are `cover`, `report_summary` and `body`; semantic child nodes are those in the artifact contract.

The global page-margin parser and frontend validator will accept values down to 1 mm so the exact 4.3 mm bottom margin is valid.

## Online editor

For course papers, creation and paper-information editing expose:

- title
- course name
- student number
- grade
- major
- academic year
- semester

Student name and college are shown from the account profile. The editor renders generated containers as explanatory/non-editable nodes and only opens rich-text editing for the four report-summary cells and four body sections.

Course metadata completeness is checked before formal export/submit. Existing graduation checks remain unchanged. The UI reports concrete missing fields and sections.

## Document assembly

`PaperDocumentAssembler` remains the single source for preview, DOCX and PDF. `PaperDocumentModel` includes the three course metadata values and semantic `sectionKey` values already persisted on chapters.

Course renderers select semantic descendants, never generic container chapters. The renderer must tolerate older course papers by using the generic path unless the paper is a course paper with the formal course template shape.

Structured references remain shared. In a formal course paper they render after the four body sections only when non-empty.

## DOCX renderer

The course renderer:

1. Loads the built-in sanitized cover shell.
2. Replaces explicit placeholder tokens across paragraphs, runs and table cells.
3. Preserves the watermark, underline shapes and review table.
4. Appends a page break, report-summary heading/table, report-body heading and the four semantic sections.
5. Maps rich-text headings, paragraphs, lists, figures, captions and tables to course-specific Word styles.
6. Uses A4 portrait with 20.0/31.7/4.3/31.7 mm margins.
7. Does not configure mirror margins, header, footer or page numbers.

The renderer never mutates or reuses the existing graduation assets.

## XHTML/PDF renderer

The course XHTML branch emits the same cover, summary and semantic body order. It uses a dedicated course-logo asset and CSS classes rather than globally forced fonts.

`PdfPaperRenderer` still embeds a readable CJK fallback font, but the fallback is scoped so course cover and heading families are not overwritten by a global `!important`. PDF generation fails explicitly when no usable Chinese font can be located.

## Local deployment

After merge, local deployment uses:

- an isolated MySQL 8 data directory under ignored `backend/localdb/mysql-data`;
- bind addresses `127.0.0.1` for MySQL, backend and frontend;
- random local database and JWT credentials;
- demo data enabled only for the isolated empty database;
- the installed SimHei font for PDF fallback;
- Vite development server so the existing local API resolution targets port 8080.

Startup records only the PIDs it owns; shutdown never kills arbitrary port owners or modifies firewall rules.

## Verification

Automated gates cover:

- V6 schema and current-version scoping;
- initialized structure/format parity;
- course metadata create/update/snapshot/document assembly;
- exact DOCX geometry, absent header/footer/page field, cover assets, summary table, section order and styles;
- XHTML order, no duplicate containers, CSS measurements and omitted empty references;
- PDF Chinese extraction and page rendering;
- frontend normalization, course metadata issues and generated-section editing rules;
- existing graduation acceptance, all backend/frontend tests and production build.

A formal course acceptance test generates DOCX, XHTML and PDF artifacts. The DOCX is converted with the locally available Word-compatible COM renderer; both source and exports are visually inspected page by page before release.


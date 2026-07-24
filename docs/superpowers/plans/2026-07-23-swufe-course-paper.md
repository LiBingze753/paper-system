# SWUFE Course Paper Implementation Plan

> **For Codex:** Execute in the existing `codex/course-paper-template` worktree. Apply TDD to every production change. Do not change the formal graduation-paper behavior.

**Goal:** Add a complete online edit, preview and formal DOCX/PDF export loop for course papers based on the uploaded SWUFE course-design sample.

**Architecture:** Route formal course papers through dedicated semantic renderers. Persist three course cover fields, publish an immutable built-in course template version, assemble all output from one document model, use a source-derived one-page DOCX cover shell, and render the remainder semantically.

**Tech stack:** Spring Boot 3, Java 17, JPA/Flyway, Apache POI, OpenHTMLToPDF/PDFBox, Vue 3, Element Plus, Vitest, MySQL 8.

**Global constraints:**

- The artifact contract in `docs/templates/swufe-course-paper-template-artifact.md` is authoritative.
- Graduation exports and their existing acceptance tests must remain unchanged.
- New course version ID is exactly `swufe-course-2026.1`.
- Course page is A4 portrait with top 20.0 mm, left/right 31.7 mm and bottom 4.3 mm.
- Formal course output has no header, footer, page number or mirrored margins.
- Course output contains one cover, one four-row report-summary table and four fixed body sections in the defined order.
- Empty structured references produce no heading or blank page.
- Existing frozen course papers remain renderable.
- Local services bind only to `127.0.0.1`, use an isolated MySQL data directory and stop only recorded PIDs.

---

## Task 1: Publish the template artifact and implementation contract

**Files:**

- Create: `docs/templates/swufe-course-paper-template-artifact.md`
- Create: `docs/superpowers/specs/2026-07-23-swufe-course-paper-design.md`
- Create: `docs/superpowers/plans/2026-07-23-swufe-course-paper.md`

**Steps:**

1. Record source and image hashes, page/package audit, exact geometry, typography, semantic slots and fidelity gates.
2. Record the selected dual-template and hybrid DOCX architecture.
3. Record the test-driven implementation sequence and local deployment safety contract.
4. Commit the documentation baseline before production changes.

## Task 2: Persist course metadata and publish template version V6

**Files:**

- Create: `backend/src/main/resources/db/migration/V6__swufe_course_paper.sql`
- Modify: `backend/src/main/java/com/papergen/entity/Paper.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperCreateRequest.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperUpdateRequest.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperCrudService.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperService.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperSnapshotAssembler.java`
- Modify: `backend/src/main/java/com/papergen/config/DataInitializer.java`
- Modify: `backend/src/main/java/com/papergen/document/TemplateStructureCodec.java`
- Modify: `backend/src/main/java/com/papergen/document/TemplateFormatCodec.java`
- Test: schema migration, initializer, codec, CRUD and snapshot tests

**Steps:**

1. Write focused failing tests for `courseName`, `academicYear`, `semester`, margin 4.3 mm and the exact semantic structure/version.
2. Run the focused tests and capture the expected red result.
3. Add nullable columns, entity/DTO/service mappings and snapshot fields.
4. Add V6 that inserts `swufe-course-2026.1` and updates only course templates.
5. Make initializer output equivalent structure/format and lower parser minimum margin to 1 mm.
6. Run focused tests until green.
7. Commit with the focused test evidence.

## Task 3: Extend the shared document model and course compliance rules

**Files:**

- Modify: `backend/src/main/java/com/papergen/document/PaperDocumentModel.java`
- Modify: `backend/src/main/java/com/papergen/document/PaperDocumentAssembler.java`
- Modify: relevant formal export/submit validator
- Test: document assembler and compliance validator tests

**Steps:**

1. Write failing tests proving the three course fields and semantic descendants enter the unified document model.
2. Write failing tests for missing course metadata/sections and for a complete valid course paper.
3. Implement the mappings and formal-course detection without changing graduation rules.
4. Enforce course completeness at the existing formal export/submit boundary while allowing draft saves.
5. Run focused tests until green and commit.

## Task 4: Build the source-faithful course DOCX renderer

**Files:**

- Add: `backend/src/main/resources/thesis/swufe-course-cover.docx`
- Add: `backend/src/main/resources/thesis/swufe-course-logo.jpeg`
- Modify: `backend/src/main/java/com/papergen/document/DocxPaperRenderer.java`
- Test: `backend/src/test/java/com/papergen/document/DocxPaperRendererTest.java`

**Steps:**

1. Produce a sanitized one-page cover shell from the uploaded DOCX with explicit metadata placeholders and no sample body content.
2. Render the shell through the local Word-compatible COM renderer and compare it with source page 1.
3. Add failing OOXML tests for exact margins, absent header/footer/PAGE fields, watermark media, populated cover slots, review table, summary table, section order and typography.
4. Add a formal-course renderer branch that replaces placeholders and appends semantic content.
5. Ensure legacy course versions and project papers continue to use the generic renderer.
6. Run focused tests until green, render the generated DOCX and inspect every page.
7. Commit renderer, assets and tests.

## Task 5: Build matching XHTML preview and PDF export

**Files:**

- Modify: `backend/src/main/java/com/papergen/document/XhtmlPaperRenderer.java`
- Modify: `backend/src/main/java/com/papergen/document/PdfPaperRenderer.java`
- Test: `backend/src/test/java/com/papergen/document/XhtmlPaperRendererTest.java`
- Test: `backend/src/test/java/com/papergen/document/PdfPaperRendererTest.java`

**Steps:**

1. Write failing tests for cover/summary/body order, exact CSS measurements, no duplicate generated containers and omitted empty references.
2. Add a failing PDF test that extracts representative Chinese content.
3. Implement the formal-course XHTML branch with the course asset and semantic descendants.
4. Scope PDF font fallback so it does not overwrite all course fonts while retaining readable CJK output.
5. Run focused tests until green and commit.

## Task 6: Extend course-paper creation and online editing

**Files:**

- Modify: `admin-web/src/views/PaperCreateView.vue`
- Modify: `admin-web/src/views/PaperEditorView.vue`
- Modify: `admin-web/src/api/client.js` if normalization is centralized there
- Modify: `admin-web/src/composables/paperRules.js`
- Modify: `admin-web/src/composables/templateModel.js`
- Test: `admin-web/src/composables/paperRules.test.js`
- Test: `admin-web/src/composables/templateModel.test.js`
- Test: relevant view/component tests

**Steps:**

1. Write failing frontend tests for course metadata normalization, missing-field issues, 1 mm margin acceptance and generated-container behavior.
2. Add course fields to creation and metadata panels and persist them through the existing optimistic-lock API.
3. Treat `cover`, `report_summary`, `body` and `references` as generated containers while keeping their semantic children editable.
4. Present concrete course completeness issues before export/submit.
5. Run focused tests, full frontend tests and production build until green.
6. Commit frontend changes.

## Task 7: Formal acceptance and regression verification

**Files:**

- Create: `backend/src/test/java/com/papergen/document/FormalCourseExportAcceptanceTest.java`
- Create: `docs/acceptance/swufe-course-paper.md`
- Generate (ignored): course DOCX, XHTML, PDF and rendered page images

**Steps:**

1. Add an acceptance fixture with all metadata, four summary cells, four body sections, lists, a figure, a caption, a data table and optional references.
2. Generate `backend/target/acceptance/swufe-course-paper.docx`, `.xhtml` and `.pdf`.
3. Audit DOCX OOXML and PDF text/page count in the test.
4. Run all backend tests, all frontend tests, production build and `scripts/verify.ps1`.
5. Render source and exported DOCX/PDF to images and visually inspect every page.
6. Run the existing formal graduation acceptance test and compare its structural assertions.
7. Record exact commands, results, hashes, page counts and visual findings in the acceptance document.
8. Run `git diff --check`, confirm only intended files and commit the evidence.

## Task 8: Review, merge and safe local deployment

**Files:**

- Add or modify local start/stop scripts only if needed; never commit generated secrets.

**Steps:**

1. Run task-level and whole-branch code reviews and fix every critical/important finding.
2. Re-run verification-after-fix before integration.
3. Merge `codex/course-paper-template` into `master` without discarding unrelated user work.
4. Initialize isolated MySQL 8 under ignored `backend/localdb/mysql-data`, bind it to `127.0.0.1`, create random root/app credentials and a fresh `paper_gen` database.
5. Start backend and Vite frontend on `127.0.0.1`, recording only owned PIDs.
6. Execute API acceptance with writes, create/edit/export one formal course paper and one formal graduation paper, and run preview/DOCX/PDF smoke checks.
7. Inspect live logs and exported files, then report local URLs, test evidence, demo credentials and owned-process shutdown instructions.


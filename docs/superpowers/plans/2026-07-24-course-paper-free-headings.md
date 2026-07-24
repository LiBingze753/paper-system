# Course Paper Free Headings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace content-specific course-paper chapters with one student-controlled rich-text body while preserving the uploaded Word template's heading styles.

**Architecture:** Keep the formal cover and summary fields as semantic chapters, introduce `report_body` as the only editable body chapter, and render its rich-text heading nodes directly. A Flyway migration updates the template contract and consolidates existing legacy body chapters without changing the formal version number.

**Tech Stack:** Vue 3, TipTap, Vitest, Spring Boot, Apache POI, XHTML/PDF rendering, MySQL 8, Flyway, JUnit 5.

## Global Constraints

- Formal course template version remains exactly `swufe-course-2026.1`.
- Fixed summary keys remain `summary_methods`, `summary_best_performance`, `summary_word_count`, and `summary_code_lines`.
- The only required editable body key is `report_body`.
- Heading levels 1, 2, and 3 retain the uploaded Word template styles.
- Existing course-paper content must not be discarded.
- Graduation-paper behavior must remain unchanged.

---

### Task 1: Formal template contract

**Files:**
- Modify: `admin-web/src/components/template/templateModel.test.js`
- Modify: `admin-web/src/components/template/templateModel.js`
- Modify: `admin-web/src/data/seed.js`
- Modify: `backend/src/test/java/com/papergen/document/TemplateStructureCodecTest.java`
- Modify: `backend/src/main/java/com/papergen/document/TemplateStructureCodec.java`
- Modify: `backend/src/main/java/com/papergen/config/DataInitializer.java`

**Interfaces:**
- Consumes: `createDefaultStructure('course')`, `TemplateStructureCodec.validateRequiredSections`.
- Produces: the required `report_body` template node.

- [ ] **Step 1: Write failing frontend and backend tests**

Assert that the course structure contains `body.children = [report_body]`, that `report_body` is required/editable with `maxLevel: 3`, and that legacy content-specific keys are absent/rejected.

- [ ] **Step 2: Run tests and verify RED**

Run:

```powershell
pnpm --dir admin-web test --run src/components/template/templateModel.test.js
.\backend\mvnw.cmd -f backend\pom.xml -Dtest=TemplateStructureCodecTest test
```

Expected: assertions fail because the four legacy keys are still required.

- [ ] **Step 3: Implement the minimal contract change**

Replace the four body child nodes with:

```json
{"key":"report_body","title":"报告正文（标题与内容由学生自行确定）","required":true,"editable":true,"maxLevel":3}
```

Update both frontend and backend required-section contracts and demo seeds.

- [ ] **Step 4: Run focused tests and verify GREEN**

Run the same two focused commands. Expected: PASS.

### Task 2: Submission validation

**Files:**
- Modify: `admin-web/src/composables/paperRules.test.js`
- Modify: `admin-web/src/composables/paperRules.js`
- Modify: `backend/src/test/java/com/papergen/document/CoursePaperComplianceValidatorTest.java`
- Modify: `backend/src/main/java/com/papergen/document/CoursePaperComplianceValidator.java`

**Interfaces:**
- Consumes: chapters with `sectionKey` and TipTap `contentJson`.
- Produces: formal-course issue lists requiring summaries plus `report_body`.

- [ ] **Step 1: Write failing tests**

Use a non-empty `report_body` containing student-authored heading levels and assert no requirement for `course_purpose`, `model_principles`, `analysis_process`, or `course_summary`.

- [ ] **Step 2: Run tests and verify RED**

Expected: validation reports the four legacy keys missing.

- [ ] **Step 3: Implement minimal validation**

Change required body keys to `report_body`; keep text-only restrictions limited to the four summary fields.

- [ ] **Step 4: Run focused tests and verify GREEN**

Expected: frontend and backend validator suites pass.

### Task 3: DOCX and XHTML/PDF rendering

**Files:**
- Modify: `backend/src/test/java/com/papergen/document/DocxPaperRendererTest.java`
- Modify: `backend/src/test/java/com/papergen/document/XhtmlPaperRendererTest.java`
- Modify: `backend/src/test/java/com/papergen/document/FormalCourseExportAcceptanceTest.java`
- Modify: `backend/src/main/java/com/papergen/document/DocxPaperRenderer.java`
- Modify: `backend/src/main/java/com/papergen/document/XhtmlPaperRenderer.java`

**Interfaces:**
- Consumes: `report_body.content` TipTap nodes.
- Produces: styled DOCX and XHTML headings without fixed topic text.

- [ ] **Step 1: Write failing renderer tests**

Create a `report_body` with headings named `学生自定一级标题`, `学生自定二级标题`, and `学生自定三级标题`. Assert those texts occur once and all four old sample topic titles are absent.

- [ ] **Step 2: Run tests and verify RED**

Expected: renderers ignore `report_body` and still emit fixed topic titles.

- [ ] **Step 3: Implement minimal renderer changes**

After the fixed `报告正文` label, render every block in `report_body` through existing rich-block rendering. Do not synthesize any body heading.

- [ ] **Step 4: Run focused renderer tests and verify GREEN**

Expected: DOCX, XHTML, PDF and acceptance tests pass.

### Task 4: Existing-paper migration

**Files:**
- Create: `backend/src/main/resources/db/migration/V7__course_paper_free_headings.sql`
- Create: `backend/src/test/java/com/papergen/config/SchemaCourseFreeHeadingsMigrationTest.java`

**Interfaces:**
- Consumes: legacy formal template and legacy course-paper chapter rows.
- Produces: updated template structure plus a single visible `report_body` carrying merged content.

- [ ] **Step 1: Write failing migration test**

Initialize the schema through V6 with a legacy course paper, migrate through V7, and assert:

```text
template body child keys = [report_body]
report_body content contains every legacy heading and paragraph in order
legacy body child rows are no longer returned as editable chapters
second migration/startup does not duplicate content
```

- [ ] **Step 2: Run test and verify RED**

Expected: V7 is absent.

- [ ] **Step 3: Implement V7**

Update `tm_template_version.structure_json`; for each eligible legacy paper, use the existing `body` row as the new editable `report_body`, append legacy headings/content in sort order, repoint attached resources/citations, and remove only the superseded legacy child rows after successful consolidation.

- [ ] **Step 4: Run migration tests and verify GREEN**

Expected: all schema migration tests pass.

### Task 5: Editor directory and neutral template preview

**Files:**
- Modify: `admin-web/src/components/template/templatePreviewModel.test.js`
- Modify: `admin-web/src/components/template/TemplatePreview.vue`
- Modify: `admin-web/src/views/PaperEditorView.vue`

**Interfaces:**
- Consumes: `report_body` chapter and formal course template identity.
- Produces: one free-body directory item and neutral heading-style preview.

- [ ] **Step 1: Write failing source/model tests**

Assert the formal preview and editor copy contain `标题与内容由学生自行确定`, and do not contain the four content-specific topic titles.

- [ ] **Step 2: Run tests and verify RED**

Expected: the preview still contains `一、课程设计目的介绍`.

- [ ] **Step 3: Implement minimal UI change**

Replace content-specific preview text with neutral level-one/two/three examples. Add an editor hint explaining that the toolbar controls heading format and students decide titles.

- [ ] **Step 4: Run frontend tests and verify GREEN**

Expected: all Vitest tests pass.

### Task 6: Full verification and local deployment

**Files:**
- Verify: `scripts/verify.ps1`
- Verify: `scripts/smoke-test.ps1`

**Interfaces:**
- Consumes: the complete implementation.
- Produces: evidence for release.

- [ ] **Step 1: Run full verification**

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\verify.ps1
```

Expected: backend tests, frontend tests, production build, source contracts and whitespace checks all pass.

- [ ] **Step 2: Restart the local backend and frontend**

Run the repository local service scripts and confirm ports 3306, 8080 and 5173 are listening.

- [ ] **Step 3: Run browser and export acceptance**

Create or open a formal course paper, confirm the directory has no fixed sample topics, enter custom heading levels, and export DOCX/PDF. Render the DOCX to PNG and inspect every page.

- [ ] **Step 4: Commit, merge and push**

Commit only task files, fast-forward `master`, push `origin/master`, and keep the user's unrelated `docs/full-requirements-acceptance.md` line-ending state untouched.

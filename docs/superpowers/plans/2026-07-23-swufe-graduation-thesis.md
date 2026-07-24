# SWUFE Graduation Thesis Implementation Plan

> **For Codex:** Execute this plan in the current isolated worktree. Apply TDD to each production change and keep the existing course/project behavior backward compatible.

**Goal:** Turn the SWUFE graduation-thesis specification into a first-class online editing and formal DOCX/PDF export workflow.

**Architecture:** Persist thesis cover metadata and semantic section keys, normalize the graduation template in demo data, assemble one enriched document model, and render its semantic sections through Web/XHTML, DOCX, and PDF. A shared formatter owns reference labels and punctuation.

**Tech Stack:** Spring Boot 3, Java 17, JPA/Flyway, Apache POI, OpenHTMLToPDF/PDFBox, Vue 3, Element Plus, Vitest.

---

## Task 1: Persist thesis metadata and semantic sections

**Files:**

- Create: `backend/src/main/resources/db/migration/V5__graduation_thesis_spec.sql`
- Modify: `backend/src/main/java/com/papergen/entity/Paper.java`
- Modify: `backend/src/main/java/com/papergen/entity/PaperChapter.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperCreateRequest.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperUpdateRequest.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperCrudService.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperSnapshotAssembler.java`
- Test: `backend/src/test/java/com/papergen/config/SchemaGraduationThesisMigrationTest.java`
- Test: `backend/src/test/java/com/papergen/service/PaperCrudServiceTest.java`

**Steps:**

1. Write migration and service tests that assert all new metadata fields and `section_key`.
2. Run the focused tests and observe failures.
3. Add the Flyway migration, entity properties and DTO fields.
4. Persist optional fields on create/update and copy template `key` to chapters.
5. Add the fields to paper maps and chapter maps.
6. Run focused tests until green.

## Task 2: Add typed reference formatting

**Files:**

- Modify: `backend/src/main/resources/db/migration/V5__graduation_thesis_spec.sql`
- Modify: `backend/src/main/java/com/papergen/entity/Reference.java`
- Modify: `backend/src/main/java/com/papergen/dto/ReferenceCreateRequest.java`
- Modify: `backend/src/main/java/com/papergen/service/ReferenceService.java`
- Create: `backend/src/main/java/com/papergen/document/ReferenceFormatter.java`
- Modify: `backend/src/main/java/com/papergen/document/PaperDocumentModel.java`
- Modify: `backend/src/main/java/com/papergen/document/PaperDocumentAssembler.java`
- Test: `backend/src/test/java/com/papergen/document/ReferenceFormatterTest.java`
- Test: `backend/src/test/java/com/papergen/service/ReferenceServiceTest.java`

**Steps:**

1. Write parameterized tests for all required document labels and terminal punctuation.
2. Run the tests and observe failure because no formatter exists.
3. Add reference fields and backward-compatible defaults.
4. Implement one formatter and expose its formatted value in the document model.
5. Run focused tests until green.

## Task 3: Publish the compliant built-in template

**Files:**

- Modify: `backend/src/main/java/com/papergen/config/DataInitializer.java`
- Modify: `backend/src/main/java/com/papergen/document/TemplateStructureCodec.java`
- Test: `backend/src/test/java/com/papergen/config/DataInitializerEnabledTest.java`
- Test: `backend/src/test/java/com/papergen/document/TemplateStructureCodecTest.java`

**Steps:**

1. Add tests for `toc`, `acknowledgements`, `back_cover`, 30 mm margins and exact heading rules.
2. Observe failures against the old graduation template.
3. Replace the initialized graduation structure and format with the normative values.
4. Require the full graduation structure while leaving other paper types compatible.
5. Run focused tests until green.

## Task 4: Build the formal XHTML/PDF document

**Files:**

- Modify: `backend/src/main/java/com/papergen/document/XhtmlPaperRenderer.java`
- Modify: `backend/src/main/java/com/papergen/document/PdfPaperRenderer.java`
- Modify: `backend/src/main/resources/application.yml`
- Add: `backend/src/main/resources/thesis/swufe-logo.jpeg`
- Add: `backend/src/main/resources/thesis/swufe-back-cover.png`
- Test: `backend/src/test/java/com/papergen/document/XhtmlPaperRendererTest.java`
- Test: `backend/src/test/java/com/papergen/document/PdfPaperRendererTest.java`

**Steps:**

1. Write tests for exact section order, automatic TOC, no duplicate cover/references, heading CSS and official assets.
2. Write a PDF test that extracts Chinese text and verifies it is not replaced by `#`.
3. Observe the focused failures.
4. Add the official assets extracted from the provided DOCX.
5. Render semantic sections and style classes from the unified model.
6. Auto-detect a readable CJK font from configured and common system paths.
7. Run focused tests until green.

## Task 5: Build the formal DOCX document

**Files:**

- Modify: `backend/src/main/java/com/papergen/document/DocxPaperRenderer.java`
- Test: `backend/src/test/java/com/papergen/document/DocxPaperRendererTest.java`

**Steps:**

1. Add OOXML-level assertions for A4, 30 mm margins, title styles, TOC field, update-fields flag, section/page-number restarts, logo and back-cover media.
2. Observe failures.
3. Refactor rendering into semantic page functions.
4. Add formal cover, declaration, abstract pages, TOC, body, references, appendix, acknowledgements and back cover.
5. Ensure special template nodes are never rendered in the generic chapter loop.
6. Run focused tests until green.

## Task 6: Extend the online editor

**Files:**

- Modify: `admin-web/src/views/PaperCreateView.vue`
- Modify: `admin-web/src/views/PaperEditorView.vue`
- Modify: `admin-web/src/api/client.js`
- Modify: `admin-web/src/composables/paperRules.js`
- Test: `admin-web/src/composables/paperRules.test.js`
- Test: `admin-web/src/api/client.test.js`
- Create: `admin-web/src/views/graduationPaperForm.test.js`

**Steps:**

1. Write tests for metadata normalization, graduation validations, non-editable generated sections and typed-reference payloads.
2. Observe failures.
3. Add the cover/metadata panel and save all metadata through the existing optimistic-lock endpoint.
4. Hide the rich editor for generated semantic sections and show explanations.
5. Extend the reference dialog with type, publication and online fields.
6. Add non-blocking length indicators plus blocking completeness checks.
7. Run frontend tests until green.

## Task 7: Full-loop acceptance and visual QA

**Files:**

- Create: `docs/acceptance/swufe-graduation-thesis.md`
- Generate (ignored/temp): acceptance DOCX, PDF, PDF page PNGs

**Steps:**

1. Run all backend tests.
2. Run all frontend tests and the production build.
3. Start the application with a temporary database and storage directory.
4. Create a complete graduation paper through the HTTP API, populate all editable sections and every major reference type, then export DOCX and PDF.
5. Inspect DOCX OOXML and PDF text/metadata.
6. Render PDF pages to PNG and visually inspect every page.
7. Attempt DOCX rendering; if no renderer is installed, record the limitation and the structural checks used instead.
8. Record evidence and remaining limitations in the acceptance document.
9. Run `git diff --check` and confirm the worktree contains no accidental files.

## Task 8: Review and handoff

1. Use the code-review skill to review the completed diff.
2. Fix all high-confidence findings and rerun affected tests.
3. Use verification-before-completion and rerun the final proof commands.
4. Commit the implementation and verification evidence.
5. Report the resulting branch, worktree, tests, real exports, and any honestly remaining limitation.

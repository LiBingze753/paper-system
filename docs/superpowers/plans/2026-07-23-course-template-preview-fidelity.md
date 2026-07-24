# Course Template Preview Fidelity Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the administrator layout preview for the formal course-paper template visually match the uploaded course-design DOCX.

**Architecture:** Add a small pure preview-model module that identifies the formal course structure and converts normalized template measurements to CSS document units. `TemplatePreview.vue` uses that contract to route the formal course template to a dedicated two-page A4 preview while preserving the generic branch for all other templates.

**Tech Stack:** Vue 3, Vitest, Vite, CSS physical units.

## Global Constraints

- The uploaded course-design DOCX is the visual authority.
- Do not change the formal graduation renderer or export contract.
- Formal course preview requires both paper type `course` and the complete formal structure.
- Formal course preview also requires selected version `swufe-course-2026.1`.
- Use `mm` for page geometry and `pt` for typography.
- Preserve the existing local API and deployment ports.

---

### Task 1: Add the testable preview routing and unit contract

**Files:**
- Create: `admin-web/src/components/template/templatePreviewModel.js`
- Create: `admin-web/src/components/template/templatePreviewModel.test.js`

**Interfaces:**
- Produces: `isFormalCoursePreview(paperType, structure, templateVersion): boolean`
- Produces: `buildTemplatePageStyle(format): Record<string, string>`

- [ ] **Step 1: Write the failing tests**

Test that only a complete formal course structure at version
`swufe-course-2026.1` selects the course branch, that a custom version `1.0.0`
and graduation never select it, and that page padding/font values contain
`mm`/`pt` units.

- [ ] **Step 2: Verify RED**

Run:

```powershell
cd admin-web
npm test -- src/components/template/templatePreviewModel.test.js
```

Expected: FAIL because `templatePreviewModel.js` does not exist.

- [ ] **Step 3: Implement the minimal pure functions**

Flatten the structure recursively, compare it with the exact required key set,
and return style values such as `20mm 31.7mm 4.3mm 31.7mm`, `12pt`, and the
normalized line height.

- [ ] **Step 4: Verify GREEN**

Run the same focused Vitest command. Expected: all focused tests pass.

### Task 2: Render the formal course template as two A4 pages

**Files:**
- Modify: `admin-web/src/components/template/TemplatePreview.vue`
- Modify: `admin-web/src/views/TemplateDetailView.vue`
- Modify: `admin-web/src/views/TemplateEditView.vue`
- Add: `admin-web/public/templates/swufe-course-logo.jpeg`

**Interfaces:**
- Consumes: `isFormalCoursePreview` and `buildTemplatePageStyle`.
- Consumes: `paperType` and selected/current template version passed by both
  parent views.

- [ ] **Step 1: Add a failing component source contract**

Extend the focused test to require the component source to contain the formal
course cover, seven metadata labels, review box, report-summary table, and a
second A4 page.

- [ ] **Step 2: Verify RED**

Run the focused test and confirm it fails because the component still contains
the generic single-page mock.

- [ ] **Step 3: Implement the two-page template**

Add the explicit `paperType` and `templateVersion` props, formal course branch,
extracted logo asset, cover metadata block, review box, summary table, and
representative report body. Keep the generic branch intact and change its page
geometry to physical CSS units.

- [ ] **Step 4: Pass paper type from both parent views**

Use `:paper-type="detail.paperType"` and `:paper-type="form.paperType"`.

- [ ] **Step 5: Verify GREEN**

Run the focused test and the complete frontend test suite.

### Task 3: Build, deploy, and visually verify

**Files:**
- Verify: `admin-web/dist`
- Verify: local template detail page

**Interfaces:**
- Consumes: local frontend `http://127.0.0.1:5173`
- Consumes: local backend `http://127.0.0.1:8080`

- [ ] **Step 1: Run the production build**

```powershell
cd admin-web
npm run build
```

Expected: exit code 0.

- [ ] **Step 2: Restart the local frontend**

Stop only the PID recorded in the PaperGen runtime directory, then run
`backend/localdb/start-frontend.ps1`.

- [ ] **Step 3: Capture the template detail preview**

Log in as the demo administrator, open the built-in course template detail
page, and capture the full preview.

- [ ] **Step 4: Compare with the retained Word render**

Verify separate cover/body sheets, watermark position, title hierarchy, seven
fields, review box, summary table, and report-body start.

- [ ] **Step 5: Run full verification and online smoke tests**

Run `scripts/verify.ps1`, then smoke-test the existing course and graduation
papers. Expected: all tests, build, contracts, previews, and exports pass.


# 三类论文统一提交批阅 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让课程、毕业和项目论文均可提交，同时保证提交前已绑定合法教师。

**Architecture:** 创建和更新由 `PaperCrudService` 校验教师并保存 `teacherId`；提交由 `PaperService` 执行最终非空保护。前端规则统一开放三类提交，并通过现有更新接口在提交前保存教师。

**Tech Stack:** Java 17、Spring Boot 3.3.5、JUnit 5、Vue 3、Vitest、Element Plus。

## Global Constraints

- 不新增或修改Flyway迁移。
- 不改变现有快照和批阅状态机。
- 教师必须与学生同学院、角色为教师且处于启用状态。
- 所有生产代码必须先有失败测试。

---

### Task 1: 后端业务规则

**Files:**
- Modify: `backend/src/test/java/com/papergen/service/PaperCrudServiceTest.java`
- Modify: `backend/src/test/java/com/papergen/service/PaperServiceTest.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperUpdateRequest.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperCrudService.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperService.java`

**Interfaces:**
- Consumes: `PUT /api/v1/papers/{id}` 与 `POST /api/v1/papers/submit`。
- Produces: `PaperUpdateRequest.teacherId`，以及提交前教师必填校验。

- [ ] **Step 1: 写失败测试**

  覆盖课程论文可无教师创建、项目论文可绑定教师、更新时可补选教师、三类论文可提交、未绑定教师拒绝提交。

- [ ] **Step 2: 验证测试失败**

  Run: `backend\\mvnw.cmd -f backend\\pom.xml -Dtest=PaperCrudServiceTest,PaperServiceTest test`

  Expected: 旧规则导致课程草稿创建失败、非课程论文提交失败且无教师提交未被专门拒绝。

- [ ] **Step 3: 最小实现**

  `PaperCrudService` 对非空教师统一校验并允许三种模板使用；更新接口保存合法 `teacherId`；`PaperService.submit` 删除论文类型限制并在生成快照前验证 `paper.teacherId != null`。

- [ ] **Step 4: 验证后端测试通过**

  Run: `backend\\mvnw.cmd -f backend\\pom.xml -Dtest=PaperCrudServiceTest,PaperServiceTest test`

  Expected: PASS。

### Task 2: 前端规则与交互

**Files:**
- Modify: `admin-web/src/composables/paperRules.test.js`
- Modify: `admin-web/src/composables/paperRules.js`
- Modify: `admin-web/src/views/PaperCreateView.vue`
- Modify: `admin-web/src/views/PaperEditorView.vue`

**Interfaces:**
- Consumes: `api.listPaperTeachers()`、`api.updatePaper()`、`api.submitPaper()`。
- Produces: 三类论文统一提交入口和提交前教师选择保护。

- [ ] **Step 1: 写失败测试**

  将 `canSubmitPaper` 期望改为三种类型在可编辑状态均返回 `true`，并将创建时教师必填期望改为 `false`。

- [ ] **Step 2: 验证测试失败**

  Run: `npm --prefix admin-web test -- --run src/composables/paperRules.test.js`

  Expected: 旧课程论文限定导致断言失败。

- [ ] **Step 3: 最小实现**

  创建页为三类模板显示可选教师；编辑页加载教师列表、保存教师、无教师时阻止提交；反馈查询和文案改为通用论文表述。

- [ ] **Step 4: 验证前端测试通过**

  Run: `npm --prefix admin-web test -- --run src/composables/paperRules.test.js`

  Expected: PASS。

### Task 3: 全量验证与合并

**Files:**
- Verify: `scripts/verify.ps1`

- [ ] **Step 1: 运行完整门禁**

  Run: `.\\scripts\\verify.ps1`

  Expected: 后端、前端测试、生产构建、契约和空白检查全部通过。

- [ ] **Step 2: 审查差异并提交**

  确认不存在迁移、密码、`student-web`、生成产物或冲突标记后提交功能分支。

- [ ] **Step 3: 合并到最新主分支并再次验证**

  合并前拉取最新 `origin/master`；合并后再次运行 `.\\scripts\\verify.ps1`，成功后推送 `master`。

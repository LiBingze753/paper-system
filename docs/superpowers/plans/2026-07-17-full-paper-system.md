# 在线论文生成系统完整需求 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在保持现有 MVP 和数据兼容的前提下，完成 `论文生成系统.html` 要求的结构化编辑、模板排版、整篇预览、DOCX/PDF、精确批阅与部署闭环。

**Architecture:** 章节使用白名单 Tiptap JSON；后端组装统一文档模型，分别适配 Web XHTML、Apache POI DOCX 和 OpenHTMLToPDF PDF；模板版本冻结结构与格式；提交快照保存完整不可变文档。

**Tech Stack:** Java 17、Spring Boot 3.3.5、Spring Data JPA、Flyway、MySQL 8、Apache POI 5.5.1、OpenHTMLToPDF 1.1.37、Vue 3、Vite 6、Element Plus、Tiptap 3.28.0、Vitest。

## Global Constraints

- 只在 `codex/full-requirements` 隔离工作树开发，绝不修改或推送远程 `master`。
- 不修改 V1—V3；数据库变化只新增迁移。
- 每项功能遵守 RED → GREEN → REFACTOR；先观察目标测试失败。
- 兼容旧纯文本章节和已有 API；新增字段优先为可选。
- 每一阶段运行相关测试，阶段结束运行 `scripts/verify.ps1`。
- 本计划中的具体包路径以 `backend/src/main/java/com/papergen` 和 `admin-web/src` 为根。

## Task 1: V4 数据迁移与结构化内容协议

**Files:**
- Create: `backend/src/main/resources/db/migration/V4__rich_document_and_annotations.sql`
- Modify: `backend/src/main/java/com/papergen/entity/PaperChapter.java`
- Modify: `backend/src/main/java/com/papergen/dto/ChapterUpdateRequest.java`
- Modify: `backend/src/main/java/com/papergen/dto/PaperDetailResponse.java`
- Create: `backend/src/main/java/com/papergen/document/RichDocumentCodec.java`
- Create: `backend/src/main/java/com/papergen/document/RichDocumentValidationException.java`
- Test: `backend/src/test/java/com/papergen/config/SchemaRichDocumentMigrationTest.java`
- Test: `backend/src/test/java/com/papergen/document/RichDocumentCodecTest.java`

- [x] 写迁移与 JSON 协议失败测试，覆盖从 V3 升级、允许节点、拒绝未知节点/危险属性、纯文本转换。
- [x] 运行目标测试并确认 RED。
- [x] 新增 V4 和实体/DTO 字段，实现白名单解析、验证、规范化与纯文本提取。
- [x] 运行目标测试至 GREEN，并回归全部后端测试。

## Task 2: 章节保存、文内引用同步与资源保护

**Files:**
- Create: `backend/src/main/java/com/papergen/entity/Citation.java`
- Create: `backend/src/main/java/com/papergen/repository/CitationRepository.java`
- Create: `backend/src/main/java/com/papergen/service/CitationService.java`
- Modify: `backend/src/main/java/com/papergen/service/ChapterService.java`
- Modify: `backend/src/main/java/com/papergen/service/ResourceService.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperCrudService.java`
- Test: `backend/src/test/java/com/papergen/service/ChapterRichContentServiceTest.java`
- Test: `backend/src/test/java/com/papergen/service/CitationServiceTest.java`
- Test: `backend/src/test/java/com/papergen/service/ResourceReferenceProtectionTest.java`

- [x] 写保存 JSON、乐观锁、引用归属/同步、图片归属、被引用图片禁止删除的失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现事务保存：验证正文 → 同步纯文本 → 同步引用 → 保存章节。
- [x] 在论文详情中兼容返回结构化内容；旧数据即时转换。
- [x] 运行目标测试至 GREEN，并回归全部后端测试。

## Task 3: 前端结构化编辑器基础

**Files:**
- Modify: `admin-web/package.json`
- Create: `admin-web/src/components/editor/RichChapterEditor.vue`
- Create: `admin-web/src/components/editor/editorSchema.js`
- Create: `admin-web/src/components/editor/FirstLineIndent.js`
- Create: `admin-web/src/components/editor/CitationNode.js`
- Create: `admin-web/src/components/editor/editorCommands.js`
- Modify: `admin-web/src/views/PaperEditorView.vue`
- Modify: `admin-web/src/store/db.js`
- Test: `admin-web/src/components/editor/editorSchema.test.js`
- Test: `admin-web/src/components/editor/editorCommands.test.js`

- [x] 添加 Tiptap 依赖并写内容归一化、命令状态、只读模式失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现标题、粗体、对齐、首行缩进和结构化内容回调。
- [x] 接入现有防抖保存、409 冲突、章节切换 flush 和旧纯文本迁移。
- [x] 运行前端目标测试至 GREEN，再运行前端全量测试与构建。

## Task 4: 光标插图、表格和文内引用 UI

**Files:**
- Create: `admin-web/src/components/editor/ImageNode.js`
- Create: `admin-web/src/components/editor/TableToolbar.vue`
- Create: `admin-web/src/components/editor/CitationPicker.vue`
- Create: `admin-web/src/components/editor/referenceLabels.js`
- Modify: `admin-web/src/components/editor/RichChapterEditor.vue`
- Modify: `admin-web/src/views/PaperEditorView.vue`
- Test: `admin-web/src/components/editor/referenceLabels.test.js`
- Test: `admin-web/src/components/editor/richContentRoundTrip.test.js`

- [x] 写图片节点、三线表属性、引用编号随文献排序变化的失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 上传后在当前光标插图，支持题注、对齐和宽度；实现表格增删行列和三线表切换。
- [x] 实现引用选择器和 `[n]` 动态显示；删除文献前提示被引用状态。
- [x] 运行前端目标测试至 GREEN，再运行全量测试与构建。

## Task 5: 模板格式协议与服务器校验

**Files:**
- Create: `backend/src/main/java/com/papergen/document/TemplateFormat.java`
- Create: `backend/src/main/java/com/papergen/document/TemplateFormatCodec.java`
- Create: `backend/src/main/java/com/papergen/document/TemplateStructureCodec.java`
- Modify: `backend/src/main/java/com/papergen/service/TemplateService.java`
- Modify: `backend/src/main/java/com/papergen/controller/TemplateController.java`
- Test: `backend/src/test/java/com/papergen/document/TemplateFormatCodecTest.java`
- Test: `backend/src/test/java/com/papergen/service/TemplateValidationServiceTest.java`

- [x] 写完整默认格式、边界值、结构层级/必填/可编辑、筛选接口失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现结构/格式默认值、严格校验、旧 JSON 补默认值和筛选查询。
- [x] 运行目标测试至 GREEN，并回归后端全量测试。

## Task 6: 可视化模板设计器与实时预览

**Files:**
- Create: `admin-web/src/components/template/StructureDesigner.vue`
- Create: `admin-web/src/components/template/FormatDesigner.vue`
- Create: `admin-web/src/components/template/TemplatePreview.vue`
- Create: `admin-web/src/components/template/templateModel.js`
- Modify: `admin-web/src/views/TemplateEditView.vue`
- Modify: `admin-web/src/views/TemplateDetailView.vue`
- Test: `admin-web/src/components/template/templateModel.test.js`

- [x] 写默认三类结构、表单序列化、旧模板归一化和版本不可变失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现结构增删/排序/层级与必填/可编辑开关，格式控件和 A4 样例预览。
- [x] 保留折叠高级 JSON 诊断入口，发布前给出字段级错误。
- [x] 运行目标测试至 GREEN，再运行前端全量测试与构建。

## Task 7: 统一文档模型与安全 Web 预览

**Files:**
- Create: `backend/src/main/java/com/papergen/document/PaperDocumentModel.java`
- Create: `backend/src/main/java/com/papergen/document/PaperDocumentAssembler.java`
- Create: `backend/src/main/java/com/papergen/document/XhtmlPaperRenderer.java`
- Create: `backend/src/main/java/com/papergen/controller/PreviewController.java`
- Create: `backend/src/main/java/com/papergen/dto/PaperPreviewResponse.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperSnapshotAssembler.java`
- Test: `backend/src/test/java/com/papergen/document/PaperDocumentAssemblerTest.java`
- Test: `backend/src/test/java/com/papergen/document/XhtmlPaperRendererTest.java`
- Test: `backend/src/test/java/com/papergen/controller/PreviewControllerTest.java`

- [x] 写完整结构、模板冻结、HTML 转义、图片/表格/引用和权限失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现统一模型、资源解析、引用编号和受控 XHTML/CSS 渲染。
- [x] 让提交快照复用统一模型并保持旧快照读取兼容。
- [x] 运行目标测试至 GREEN，并回归后端全量测试。

## Task 8: 前端整篇分页预览

**Files:**
- Create: `admin-web/src/views/PaperPreviewView.vue`
- Create: `admin-web/src/components/preview/PaperPages.vue`
- Create: `admin-web/src/components/preview/previewModel.js`
- Modify: `admin-web/src/router/index.js`
- Modify: `admin-web/src/views/PaperEditorView.vue`
- Modify: `admin-web/src/store/db.js`
- Test: `admin-web/src/components/preview/previewModel.test.js`

- [x] 写页面配置、资源 URL 重写、加载/错误/只读状态失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现 A4 分页视图、页边距、页眉页脚、页码、封面/正文/附录/文献展示。
- [x] 编辑器增加“整篇预览”，保存 flush 后打开预览。
- [x] 运行目标测试至 GREEN，再运行前端全量测试与构建。

## Task 9: 模板驱动 DOCX

**Files:**
- Refactor: `backend/src/main/java/com/papergen/service/DocxExportService.java`
- Create: `backend/src/main/java/com/papergen/document/DocxPaperRenderer.java`
- Test: `backend/src/test/java/com/papergen/document/DocxPaperRendererTest.java`
- Modify: `backend/src/test/java/com/papergen/service/DocxExportServiceTest.java`

- [x] 用 POI 重新打开结果，写页面尺寸/边距、样式、页眉页脚页码、表格边框、图片、引用和文献失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 让 DOCX 服务调用统一文档模型并按模板格式渲染所有节点。
- [x] 保留旧纯文本和缺省模板格式的安全默认值。
- [x] 运行目标测试至 GREEN，并回归后端全量测试。

## Task 10: 真实 PDF 导出

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/java/com/papergen/document/PdfPaperRenderer.java`
- Create: `backend/src/main/java/com/papergen/service/PdfExportService.java`
- Create: `backend/src/main/java/com/papergen/controller/PdfExportController.java`
- Modify: `backend/src/main/resources/application.yml`
- Test: `backend/src/test/java/com/papergen/document/PdfPaperRendererTest.java`
- Test: `backend/src/test/java/com/papergen/controller/PdfExportControllerTest.java`
- Modify: `admin-web/src/store/db.js`
- Modify: `admin-web/src/views/PaperEditorView.vue`

- [x] 写 PDF 魔数、页数、中文/正文/表格/图片、权限和缺失字体错误失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 引入 OpenHTMLToPDF 1.1.37，共用 XHTML 渲染器，嵌入配置字体并输出下载响应。
- [x] 前端增加 PDF 导出并处理文件名与错误。
- [x] 运行后端/前端目标测试至 GREEN，再运行全量验证。

## Task 11: 精确快照批注

**Files:**
- Modify: `backend/src/main/java/com/papergen/entity/Annotation.java`
- Modify: `backend/src/main/java/com/papergen/dto/AnnotationCreateRequest.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperService.java`
- Create: `backend/src/main/java/com/papergen/document/SnapshotSelectionVerifier.java`
- Modify: `admin-web/src/views/ReviewDetailView.vue`
- Create: `admin-web/src/components/review/SnapshotAnnotator.vue`
- Create: `admin-web/src/components/review/selectionAnchor.js`
- Test: `backend/src/test/java/com/papergen/document/SnapshotSelectionVerifierTest.java`
- Test: `backend/src/test/java/com/papergen/service/ExactAnnotationServiceTest.java`
- Test: `admin-web/src/components/review/selectionAnchor.test.js`

- [x] 写有效选区、越界、伪造文本、非指定教师、旧章节级批注兼容失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 从不可变提交快照复核锚点并保存选中文本；实现只读正文选区和高亮。
- [x] 学生编辑/历史页显示精确批注，零范围旧批注降级为章节意见。
- [x] 运行目标测试至 GREEN，并回归前后端全量测试。

## Task 12: 完整筛选、权限和兼容性收口

**Files:**
- Modify: `backend/src/main/java/com/papergen/service/PaperCrudService.java`
- Modify: `backend/src/main/java/com/papergen/service/TemplateService.java`
- Modify: `admin-web/src/views/PaperCreateView.vue`
- Modify: `admin-web/src/views/TemplateListView.vue`
- Test: `backend/src/test/java/com/papergen/controller/FullAuthorizationContractTest.java`
- Test: `admin-web/src/composables/paperRules.test.js`

- [x] 写学院/类型模板筛选、课程教师学院匹配、跨学生 403、非课程无提交、旧数据打开失败测试。
- [x] 运行目标测试并确认 RED。
- [x] 实现筛选和所有权校验，统一 401/403/404/409/422 前端反馈。
- [x] 运行目标测试至 GREEN，并回归全量验证。

## Task 13: 部署、文档与端到端验收

**Files:**
- Modify: `scripts/verify.ps1`
- Modify: `.workflow/pr-check.yml`
- Modify: `README.md`
- Modify: `docs/api_summary.md`
- Modify: `docs/auto-deploy.md`
- Create: `docs/full-requirements-acceptance.md`
- Create: `scripts/smoke-test.ps1`

- [x] 为预览、PDF、结构化保存和批注补契约 smoke tests；确保脚本不含凭据。
- [x] 文档化 MySQL、存储目录、JWT、CJK 字体、前端 API 地址和生产构建。
- [x] 按原始 HTML 逐条生成需求—实现—测试追踪矩阵。
- [x] 运行后端全量测试、前端全量测试、生产构建和 smoke test。
- [x] 人工执行管理员 → 学生 → 教师 → 学生 → 教师完整流程，检查 DOCX/PDF 可打开且内容一致。

## Task 14: 最终回归与本地分支交付

- [x] 运行 `scripts/verify.ps1` 并保存零失败证据。
- [x] 检查 `git diff --check`、敏感信息、生成物、迁移顺序和 API 文档一致性。
- [x] 对照 `论文生成系统.html` 完成最终差距复核，不把部分实现标记为完成。
- [x] 使用 `superpowers:requesting-code-review` 做独立审查并修复问题。
- [x] 使用 `superpowers:verification-before-completion` 获取最新验证证据。
- [x] 使用 `superpowers:finishing-a-development-branch` 整理本地交付；不推送远程 `master`。

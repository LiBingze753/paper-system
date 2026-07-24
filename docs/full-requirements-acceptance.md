# 论文生成系统完整需求验收矩阵

依据 `论文生成系统.html` 的目标需求整理。自动化证据由 `scripts/verify.ps1` 统一运行；需要浏览器或 Word/PDF 阅读器判断的项目列为人工验收。

| 原始需求 | 实现位置 | 自动化/人工证据 | 状态 |
|---|---|---|---|
| 管理员、学生、教师登录与角色权限 | Spring Security/JWT、前端角色路由 | `SecurityConfigMvcTest`、`FullAuthorizationContractTest` | 已实现 |
| 学院增删改查与启停 | `CollegeController/CollegeService`、学院页 | 后端学院测试；管理员人工操作 | 已实现 |
| 按学院和课程/毕业/项目管理模板 | `TemplateService`、模板筛选页 | `TemplateValidationServiceTest`、前端筛选测试 | 已实现 |
| 模板启用、版本化、历史只读，新论文绑定最新版本 | `paper_template/template_version`、`PaperCrudService` | 模板与论文 CRUD 测试 | 已实现 |
| 固定封面、摘要/关键词、正文层级、附录、参考文献结构 | `TemplateStructureCodec`、可视化结构设计器 | `TemplateStructureCodecTest`、模板预览 | 已实现 |
| 页边距、字体、字号、行距、缩进、页眉页脚页码 | `TemplateFormatCodec`、格式设计器、三种渲染器 | 格式测试、`DocxPaperRendererTest`、`PdfPaperRendererTest` | 已实现 |
| 学生按学院和类型选模板创建三类论文 | `PaperCreateView`、`POST /papers` | `PaperCrudServiceTest`、前端规则测试 | 已实现 |
| 结构化章节编辑、标题、粗体、对齐、首行缩进 | `RichChapterEditor`、`RichDocumentCodec` | 编辑器命令/往返测试、后端白名单测试 | 已实现 |
| 本地图片在光标位置插入并设置题注/宽度/对齐 | Tiptap image 节点、资源 API | 富文本往返、资源权限与导出图片测试 | 已实现 |
| 自定义网格表与学术三线表 | Tiptap table 节点、DOCX/XHTML/PDF 渲染 | Schema、DOCX、PDF 测试 | 已实现 |
| 参考文献维护、排序、模板格式和正文引用联动 | 引用节点、`CitationService/ReferenceService` | 引用同步、删除保护、导出测试 | 已实现 |
| 手动保存、防抖自动保存、云端恢复、并发 409 | `ChapterService`、`chapterSave` | 后端锁版本与前端防抖测试 | 已实现 |
| 整篇 Web 分页预览 | `PreviewController`、`PaperPages` | XHTML/预览模型测试；浏览器人工检查 | 已实现 |
| 真实 DOCX 与 PDF，包含完整格式/表/图/引用 | `DocxPaperRenderer/PdfPaperRenderer` | POI/PDFBox 重新打开验证；Word/PDF 阅读器人工检查 | 已实现 |
| 课程论文指定教师、提交锁定 | `PaperService.submit`、教师同学院校验 | 状态机与权限测试 | 已实现 |
| 教师在不可变快照精确选区批注 | `SnapshotSelectionVerifier/SnapshotAnnotator` | 精确选区、伪造/越界、前端分段测试 | 已实现 |
| 总评、分数、等级、退回、重提、通过 | `ReviewService/PaperService`、教师批阅页 | `PaperServiceTest`；完整角色流程人工检查 | 已实现 |
| 双方查看批注与提交/批阅历史 | 编辑器反馈、历史页、时间线 API | 历史和批注测试；双方账号人工检查 | 已实现 |
| 前后端分离并可部署 | Spring Boot API、Vite 构建、Nginx/系统服务脚本 | `verify.ps1`、`smoke-test.ps1`、服务器演练 | 已实现 |

## 最终人工流程

1. 管理员创建三个类型的模板，配置章节和页面格式，发布新版本并确认旧版本仍可查看。
2. 学生创建三类论文，使用粗体/对齐/缩进、行内图片、网格表/三线表、参考文献和引用，刷新后内容保持。
3. 打开整篇分页预览，分别下载 DOCX/PDF，用 Word 和 PDF 阅读器确认封面、页边距、页眉页脚、页码、表格、图片、引用与文献。
4. 确认三类论文在选择教师后均可提交；提交后只读，非指定教师不可见。
5. 指定教师选择快照原文添加精确批注并退回；学生查看引用原文、修改重提；教师填写总评、分数、等级并通过。
6. 双方检查所有提交、退回、重提、批注和通过记录；另一学生直接访问论文 ID 返回 403。

## 2026-07-17 本地真实 E2E 证据

- 课程论文创建后写入结构化正文、行内 PNG、三线表和正文引用；整篇预览同时出现正文、`<table>` 与 `<img>`。
- 下载结果的 PDF 魔数为 `%PDF`、DOCX 魔数为 `PK`，自动化测试还分别使用 PDFBox 与 Apache POI 重新打开并检查内容关系。
- 第 1 版提交后，指定教师对快照中的 `98%` 添加精确批注并退回；学生修改为 `99%` 后保存成功并生成第 2 版快照。
- 指定教师以 95 分、`EXCELLENT` 等级通过，论文进入 `completed`，时间线返回 8 条记录。
- 新建另一学生账号直接访问同一论文，服务端返回 HTTP 403。

## 有意不扩展的范围

原始 HTML 未要求多人实时协作、公式排版、JWT 黑名单、异步导出队列或全文审计搜索；当前实现不将这些额外能力计入验收。

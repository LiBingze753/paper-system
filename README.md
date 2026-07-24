# 在线论文文档自动生成系统

六人协作开发的前后端分离论文系统。系统提供账户鉴权、学院与版本化模板管理、课程/毕业/项目三类论文、结构化章节编辑、行内图片、网格表/三线表、引用联动、整篇分页预览、真实 DOCX/PDF，以及三类论文提交、指定教师精确批注、评分退回重提和历史查询闭环。完整接口见 [API 总表](docs/api_summary.md)，逐项验收见 [完整需求验收矩阵](docs/full-requirements-acceptance.md)。

## 技术栈

- 后端：Java 17、Spring Boot 3.3.5、Spring Data JPA、Flyway、MySQL 8
- 前端：Vue 3、Vite 6、Element Plus、Tiptap
- 文档渲染：Apache POI 5.5.1、OpenHTMLToPDF 1.1.37
- 接口：`/api/v1/**`，统一响应 `{code,message,data}`

## 当前集成基线

- 论文状态：`draft`、`editing`、`submitted`、`reviewing`、`returned`、`completed`
- 论文规范路径：`/api/v1/papers`
- 批阅规范路径：`/api/v1/reviews`
- 兼容路径：`/api/v1/paper`（已弃用，仅用于旧客户端迁移）
- 提交快照表：`sub_snapshot`
- 论文并发：`paper_paper.lock_version`负责乐观版本控制，提交和批阅在读取论文时获取行级写锁，并由快照版本唯一约束兜底
- 批阅权限：当前登录用户ID必须等于`paper_paper.teacher_id`

- 创建论文时绑定启用模板的当前版本并固化章节树
- 章节和论文标题保存使用 `lockVersion`，旧版本返回 409
- 图片仅支持 PNG/JPEG、最大 5 MiB，存储目录由 `PAPER_STORAGE_DIR` 配置
- DOCX/PDF 共用冻结模板与统一文档模型，包含页面设置、标题正文、图片、表格、引用和参考文献
- PDF 中文字体由 `PAPER_CJK_FONT` 指定；生产环境应配置可读的 CJK 字体文件
- 三类论文提交前必须选择教师，提交后锁定，支持退回修改、重新提交、评分通过与历史追踪
- 精确批注的选区在服务端对不可变快照复核，旧章节级批注继续可读

## 一键验证

Windows PowerShell：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify.ps1
```

该脚本会执行后端全量测试、前端干净安装、Vitest、生产构建、关键 API 源码契约 smoke 和 Git 空白检查。每个合并请求都必须通过全部检查。

部署后的在线 smoke（账号通过参数或环境变量提供，不写入仓库）：

```powershell
$env:SMOKE_USERNAME='smoke-user'
$env:SMOKE_PASSWORD='从安全配置读取'
powershell -ExecutionPolicy Bypass -File scripts/smoke-test.ps1 -BaseUrl 'https://example.edu/api/v1' -PaperId 1
```

生产环境至少配置 `MYSQL_URL`、`MYSQL_USER`、`MYSQL_PASSWORD`、不少于 32 字节的 `JWT_SECRET`、持久化 `PAPER_STORAGE_DIR` 和 `PAPER_CJK_FONT`。

## 项目结构

- `backend/`：Spring Boot API、Flyway迁移和后端测试
- `admin-web/`：Vue管理端
- `docs/`：需求、概要设计、接口和协作契约
- `.workflow/`：Gitee Go流水线配置

## 协作流程

1. 从最新 `master` 创建 `feature/<成员号>-<模块>` 分支。
2. 数据库变更只允许新增 `backend/src/main/resources/db/migration/V*__*.sql`。
3. 新行为先写失败测试，再写最小实现。
4. 推送分支并创建合并请求，禁止直接在 `master` 开发。
5. 组长确认后端测试、前端构建和接口文档均已更新后合并。

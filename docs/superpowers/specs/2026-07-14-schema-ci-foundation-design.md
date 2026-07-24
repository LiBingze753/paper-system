# 数据库与持续集成基线设计

## 目标

为六人并行开发建立唯一数据库契约、论文核心模型和统一质量门禁，避免各模块自行建表、接口字段漂移或未经测试直接合并。

## 范围

- 使用 Flyway 管理 13 张业务表的 V1 基线。
- 统一现有实体表名为 `sys_*`、`tm_*`、`paper_*`、`res_*`、`ref_*`、`sub_*`、`rev_*`、`exp_*`。
- Hibernate 从自动改表切换为只校验结构。
- 建立 `Paper`、`PaperChapter`、`PaperStatus` 及对应 Repository，作为3—6号共同依赖。
- 增加 H2 MySQL 兼容模式迁移测试。
- 增加 Gitee Go PR 验证配置和本地 PowerShell 验证脚本。

## 非目标

- 不实现论文创建、保存、提交、批阅、文献和导出的业务接口。
- 不在本阶段实现页面或富文本编辑器。
- 不迁移当前开发机上由 Hibernate 自动创建的演示数据库；启用 Flyway 后开发成员需重建一次 `paper_gen` 数据库。

## 数据库设计

`V1__baseline_schema.sql` 一次性创建：

1. `sys_college`
2. `sys_user`
3. `tm_template`
4. `tm_template_version`
5. `paper_paper`
6. `paper_chapter`
7. `res_resource`
8. `ref_reference`
9. `ref_citation`
10. `sub_snapshot`
11. `rev_review`
12. `exp_export_task`
13. `audit_log`

现有 Java 枚举继续使用小写字符串，避免破坏当前前后端契约：角色为 `admin/student/teacher`，启停状态为 `enabled/disabled`，论文类型为 `graduation/course/project`。模板版本沿用语义化字符串版本号和 `format_json` 字段。

论文通过 `lock_version` 乐观锁检测并发保存；课程论文可绑定教师；论文始终绑定创建时的模板版本。章节通过 `parent_id`、`level`、`sort_order` 表达树结构。

## 数据流与边界

- 2号只维护 `sys_*` 与 `tm_*` 对应业务。
- 3号以 `PaperRepository`、`PaperChapterRepository` 实现论文和草稿业务。
- 4号使用论文、章节、模板版本数据实现文献和导出。
- 5号基于论文状态与快照表实现提交批阅。
- 6号通过章节与资源接口实现在线编辑器。
- 1号维护 Flyway、公共契约、测试与合并门禁。

## 错误与兼容策略

- Flyway 校验失败时应用拒绝启动，禁止自动修补生产结构。
- 旧的 `college`、`paper_template`、`template_version` 演示表不自动改名，避免不透明的数据转换；开发环境按 README 明确步骤重建。
- SQL 使用 MySQL 8 语法，并通过 H2 `MODE=MySQL` 在测试中验证全部表可迁移、JPA 实体可校验。

## 验收标准

- `mvn test` 能执行迁移并验证 13 张表存在。
- `Paper` 与 `PaperChapter` 可通过 Repository 保存和读取，乐观锁初始值正确。
- `npm ci && npm run build` 成功。
- Gitee Go PR 流水线包含后端测试和前端构建两个任务。
- `spring.jpa.hibernate.ddl-auto=validate`，仓库中不再依赖 `backend/sql/init.sql` 作为运行时建表入口。

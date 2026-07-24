# 在线论文文档自动生成系统数据库设计

本文档与`backend/src/main/resources/db/migration/V1__baseline_schema.sql`保持一致。Flyway迁移是数据库结构的唯一可执行来源；已合并的迁移不得修改，后续变更必须新增连续版本脚本。

## 1. 基线与通用规则

- 数据库：MySQL 8，字符集使用`utf8mb4`。
- 主键：所有业务表统一使用自增`BIGINT id`。
- 时间：统一使用`created_at`、`updated_at`、`submitted_at`、`published_at`等`TIMESTAMP(6)`字段。
- 枚举：数据库和Java统一使用小写英文值。
- 结构化扩展数据：使用MySQL `JSON`；正文和快照等大文本使用`LONGTEXT`。
- Hibernate只执行`validate`，禁止自动建表或改表。

## 2. 表结构总览

| 表名 | 用途 | 关键字段 |
|---|---|---|
| `sys_college` | 学院 | `name`、`code`、`status` |
| `sys_user` | 用户与角色 | `username`、`password_hash`、`role`、`college_id` |
| `tm_template` | 论文模板 | `college_id`、`paper_type`、`current_version` |
| `tm_template_version` | 不可变模板版本 | `template_id`、`version_no`、`structure_json`、`format_json` |
| `paper_paper` | 论文主记录 | `student_id`、`teacher_id`、`template_version_id`、`lock_version`、`status`、`submitted_at`、`current_snapshot_id`、`is_locked` |
| `paper_chapter` | 论文章节树 | `paper_id`、`parent_id`、`level_no`、`sort_order`、`required_flag` |
| `res_resource` | 图片/表格资源 | `paper_id`、`chapter_id`、`resource_type`、`style_json` |
| `ref_reference` | 参考文献 | `paper_id`、`authors`、`title`、`order_no` |
| `ref_citation` | 正文引用锚点 | `reference_id`、`chapter_id`、`anchor_pos` |
| `submission_snapshot` | 提交快照 | `id`、`paper_id`、`content_json`、`version`、`operator_id`、`operator_role`、`snapshot_type`、`is_current`、`submit_time` |
| `rev_review` | 批阅结果 | `snapshot_id`、`chapter_id`、`annotations`、`review_result` |
| `exp_export_task` | 导出任务 | `paper_id`、`export_type`、`status`、`file_path` |
| `audit_log` | 审计日志 | `user_id`、`operation`、`ip_address`、`detail` |

## 3. 关系与删除策略

```mermaid
erDiagram
    SYS_COLLEGE ||--o{ SYS_USER : contains
    SYS_COLLEGE ||--o{ TM_TEMPLATE : owns
    TM_TEMPLATE ||--o{ TM_TEMPLATE_VERSION : versions
    SYS_USER ||--o{ PAPER_PAPER : writes
    TM_TEMPLATE_VERSION ||--o{ PAPER_PAPER : binds
    PAPER_PAPER ||--o{ PAPER_CHAPTER : contains
    PAPER_PAPER ||--o{ REF_REFERENCE : owns
    REF_REFERENCE ||--o{ REF_CITATION : cited_by
    PAPER_CHAPTER ||--o{ REF_CITATION : contains
    PAPER_PAPER ||--o{ SUB_SNAPSHOT : submits
    SUB_SNAPSHOT ||--o{ REV_REVIEW : reviewed_by
    PAPER_PAPER ||--o{ EXP_EXPORT_TASK : exports
```

- 删除学院时，`sys_user.college_id`置空，保留用户；存在模板时仍由业务层禁止删除学院。
- 删除教师用户时，`paper_paper.teacher_id`置空，保留论文。
- 删除论文时，级联删除章节、资源、文献、引用、快照和导出任务。
- 删除章节时，级联删除子章节、资源和引用；历史批阅的`chapter_id`置空。
- 删除用户时，审计日志的`user_id`置空，保留审计事实。

## 4. 关键约束

- `sys_college.code`、`sys_user.username`全局唯一。
- 模板版本由`(template_id, version_no)`唯一标识；论文必须绑定具体`template_version_id`，不得只绑定“当前版本”。
- `paper_paper.lock_version`由JPA `@Version`维护，用于多人编辑的乐观锁；冲突返回HTTP 409。
- 参考文献序号`(paper_id, order_no)`唯一。
- 提交快照版本`(paper_id, version_seq)`唯一。
- 引用锚点`(paper_id, reference_id, chapter_id, anchor_pos)`唯一。

## 5. 标准枚举

| 领域 | 值 |
|---|---|
| 启用状态 | `enabled`、`disabled` |
| 用户角色 | `admin`、`student`、`teacher` |
| 论文类型 | `course`、`graduation`、`project` |
| 论文状态 | `draft`、`editing`、`submitted`、`reviewing`、`returned`、`completed` |
| 资源类型 | `image`、`table` |
| 导出类型 | `docx`、`pdf` |
| 导出状态 | `pending`、`processing`、`done`、`failed` |

## 6. 六人协作约束

1. 从最新`master`创建个人功能分支。
2. 涉及数据库的功能必须先核对本文件和V1迁移。
3. 后续结构变化只能新增`V2__...sql`、`V3__...sql`等迁移，禁止修改已发布V1。
4. 新增外键时必须明确删除策略，并在迁移测试中验证关键约束。
5. 合并前运行`powershell -ExecutionPolicy Bypass -File scripts/verify.ps1`。

# 集成基线修复设计

## 目标

在不修改已发布 Flyway V1 基线的前提下，恢复后端数据库、JPA 实体、接口契约和权限模型的一致性，使全新数据库能够迁移并启动，后端自动化测试能够通过，并为学生编辑、文献、导出等后续模块提供唯一公共契约。

## 范围

本次只修复集成基线：论文核心实体、提交快照、批阅状态、教师数据权限、控制器路径兼容、数据库迁移、公共文档和自动化测试。

本次不实现学生编辑页面、图片与表格资源、参考文献业务、Word/PDF 导出或完整教师端页面。这些能力在基线合并后分别设计和实现。

## 方案选择

采用“契约优先重整”，而不是仅给现有实体补齐所有缺失列。公共契约中的 `template_version_id` 和 `lock_version` 分别作为模板版本绑定与乐观锁的唯一来源；提交版本由快照表的 `version_seq` 表示，不在 `paper_paper` 中维护第二套手动版本号。

V1 保持不可变。所有结构修复写入新的 `V2__repair_integration_contract.sql`，以保证已有数据库和全新数据库都遵循同一迁移路径。

## 数据模型

### paper_paper

- 保留 `template_version_id`，删除 Java 实体中冗余的 `templateId` 属性和对应仓库查询方法。
- 保留 `lock_version` 并由 JPA `@Version` 管理；删除 Java 实体中的手动 `version` 属性以及服务中的人工递增。
- V2 新增 `is_locked BOOLEAN NOT NULL DEFAULT FALSE`，用于提交后的业务编辑锁定。
- V2 新增 `current_snapshot_id BIGINT NULL`，指向当前提交快照。
- `submitted_at` 在首次提交和重新提交时更新。

### sub_snapshot

`sub_snapshot` 是唯一正式提交快照表，字段统一为：

- `id`
- `paper_id`
- `version_seq`
- `content_json`
- `snapshot_type`
- `operator_id`
- `operator_role`
- `submit_time`
- `is_current`
- `created_at`

V2 将旧 `sub_snapshot` 迁移为上述结构，并吸收 `sub_submission_snapshot` 中已经存在的数据；迁移完成后删除重复的 `sub_submission_snapshot`。`SubmissionSnapshot` 实体映射 `sub_snapshot`，其 `version` 属性映射 `version_seq`。

`review_record.snapshot_id` 和 `paper_paper.current_snapshot_id` 都引用该表。一个论文最多只能有一个 `is_current = TRUE` 的快照，由服务事务保证切换顺序。

### 状态

正式状态集合为：

`draft`、`editing`、`submitted`、`reviewing`、`returned`、`completed`。

删除 `approved`。教师通过论文时直接进入 `completed`；退回进入 `returned` 并解除业务锁；提交或重新提交进入 `submitted` 并加锁。

## API 契约

正式论文前缀统一为 `/api/v1/papers`，正式批阅前缀统一为 `/api/v1/reviews`。

为避免尚未合并的团队代码立即失效，第一阶段保留现有 `/api/v1/paper` 路径作为兼容别名。兼容路径调用相同服务，不复制业务逻辑，并在 API 文档中标注为过渡接口。

本次只规范现有能力：

- 提交论文
- 批阅论文
- 查看论文详情与历史
- 查询、添加、修改和删除批注

论文 CRUD、章节保存和待批阅列表属于后续最小业务闭环，不在本次基线修复中伪造空接口。

## 权限规则

- 学生只能查看和提交 `student_id` 等于当前用户 ID 的论文。
- 教师只能查看、批注和批阅 `teacher_id` 等于当前用户 ID 的论文。
- 教师批阅前还必须确认论文状态为 `submitted`。
- 管理员可以查看论文元数据和详情，但本次不提供任何管理员修改论文内容的接口。
- 批注的修改和删除仍只允许批注创建者执行。

所有权限判断集中在 `PaperService` 的明确守卫方法中，详情、历史、批注和批阅复用相同规则，避免端点之间产生权限差异。

## 错误处理

- 非论文所属学生提交：HTTP 403。
- 非指定教师查看、批注或批阅：HTTP 403。
- 非法状态转换、空内容和重复提交：HTTP 400。
- 乐观锁冲突：HTTP 409。
- 论文或当前快照不存在：HTTP 404。

错误继续使用统一 `{code,message,data}` 响应格式。

## 测试设计

实施按测试驱动顺序完成：

1. 数据库上下文测试先复现当前缺列和错表问题，再通过 V2 与实体映射修复。
2. 持久化测试验证论文保存、`lock_version`、`template_version_id` 和 `sub_snapshot.version_seq`。
3. 服务测试先证明非指定教师当前能够越权，再加入守卫使测试通过。
4. 服务测试验证通过进入 `completed`、退回进入 `returned`、提交锁定和退回解锁。
5. MVC 测试验证正式路径与兼容路径都调用同一行为，并继续要求 JWT 认证。
6. 最终运行仓库 `scripts/verify.ps1`，要求后端零失败且前端生产构建成功。

## 文档同步

实现完成时同步修改：

- `docs/development-contract.md`
- `docs/api_summary.md`
- `backend/README.md`
- 根目录 `README.md`

文档必须只描述已经实现的正式接口，并将兼容路径明确标记为过渡用途。

## 验收标准

- 全新 H2/MySQL 兼容测试库可以从 V1、V2 顺序迁移并通过 Hibernate `validate`。
- 后端测试零失败，前端生产构建成功。
- 数据库中不存在两套活动提交快照模型。
- Java 论文实体不存在冗余 `templateId` 或手动 `version`。
- 非指定教师无法查看、批注或批阅论文。
- 批阅通过后的状态为 `completed`。
- 正式接口和兼容接口共享业务实现。
- Git 中不提交本地密码、构建产物或开发数据库。

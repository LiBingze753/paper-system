# 六人并行开发契约

本文件是编码阶段的公共边界。需求和概要设计描述业务目标；Flyway迁移、Java公共类型和本文件共同定义可执行契约。

## 1. 公共规范

- API前缀：`/api/v1`
- JWT请求头：`Authorization: Bearer <token>`
- 成功响应：`{"code":0,"message":"success","data":...}`
- 失败响应：HTTP状态码与`code`一致使用400、401、403、404、409、500。
- 时间：后端使用`Instant`，JSON按Asia/Shanghai配置输出。
- 枚举值：`PaperStatus`等契约枚举使用小写英文；例外是`ReviewAction`固定为`RETURN/PASS`，`ReviewGrade`固定为`EXCELLENT/GOOD/MEDIUM/PASS/FAIL`。

## 2. 数据库唯一来源

`backend/src/main/resources/db/migration/V1__baseline_schema.sql`是不可变的初始迁移；当前有效结构由V1与V2组成的完整Flyway迁移链共同定义。任何人不得直接修改已提交的迁移，也不得依赖Hibernate自动建表；后续变更必须新增连续版本的Flyway脚本。

标准表：

```text
sys_college        sys_user
tm_template        tm_template_version
paper_paper        paper_chapter
res_resource       ref_reference       ref_citation
sub_snapshot       review_record       annotation
paper_status_log
exp_export_task    audit_log
```

`rev_review`是V1遗留表，为兼容已部署数据库暂时保留，不属于当前批阅流程的标准表；当前批阅记录只写入`review_record`。

论文并发控制字段为`paper_paper.lock_version`。提交和批阅事务先通过`PaperRepository.findByIdForUpdate`获取论文行的悲观写锁，再读取或切换当前快照；`sub_snapshot`的`(paper_id, version_seq)`唯一约束作为最终防线。创建论文时必须保存`template_version_id`，后续模板发布不得改变已有论文绑定版本。

## 3. 公共Java接口

- `PaperStatus`：`draft/editing/submitted/reviewing/returned/completed`
- `PaperRepository.findByStudentIdOrderByUpdatedAtDesc(studentId)`：学生论文列表。
- `PaperRepository.findByTeacherIdAndStatusOrderBySubmittedAtAsc(teacherId,status)`：教师待处理论文。
- `PaperChapterRepository.findByPaperIdOrderBySortOrderAsc(paperId)`：论文章节列表。
- `Paper.lockVersion`由JPA `@Version`维护；乐观锁冲突和可识别的提交版本唯一冲突必须转换为统一HTTP 409响应。

## 4. 当前HTTP契约

- 论文规范路径：`/api/v1/papers`。
- 批阅规范路径：`/api/v1/reviews`。
- `/api/v1/paper`是已弃用的兼容路径，仅用于旧客户端迁移。
- 批阅、新增批注及教师可见性检查必须使用服务端JWT身份；当前登录用户ID必须等于`paper_paper.teacher_id`，不得信任请求参数传入的教师ID。更新或删除批注则按批注的`creatorId`校验，只允许创建者操作。
- 提交快照唯一表为`sub_snapshot`；论文乐观锁唯一字段为`paper_paper.lock_version`。

资源、参考文献、导出、论文CRUD、章节编辑、批阅列表和快照查询均为规划接口，不属于当前已实现基线，详见[API接口总表](api_summary.md#规划接口)。

## 5. 模块与目录所有权

| 成员 | 模块 | 主要目录/命名空间 |
|---|---|---|
| 1号 | 集成、迁移、CI、公共契约 | `common/`、`config/`、`db/migration/`、`.workflow/` |
| 2号 | M01—M03鉴权、学院、模板、用户 | `/auth`、`/users`、`/colleges`、`/templates` |
| 3号 | M04、M07论文与草稿 | `/papers`、`PaperService` |
| 4号 | M06、M08文献与导出 | `/references`、`/export` |
| 5号 | M09—M11提交、批阅、版本 | `/reviews`、快照与状态流转服务 |
| 6号 | M05在线编辑与资源 | `/resources`、章节编辑接口、学生编辑页面 |

跨所有权修改必须在合并请求说明原因，并由对应成员确认。

## 6. 分支与验收

- 分支格式：`feature/<成员号>-<简短模块名>`。
- 每个新行为必须有先失败、后通过的自动化测试。
- 每次提交只包含一个可独立审查的目标。
- 合并前执行`powershell -ExecutionPolicy Bypass -File scripts/verify.ps1`。
- Gitee Go需要由仓库管理员首次开通；开通后读取`.workflow/PRPipeline.yml`对合并请求自动验证。

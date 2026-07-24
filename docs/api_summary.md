# Summer 论文管理系统 - API接口总表

## 基准信息

- Base URL：`https://<部署域名>/api/v1`（本地默认 `http://localhost:8080/api/v1`）
- 认证方式：`Authorization: Bearer <token>`（JWT）
- 统一响应：`{"code":0,"message":"success","data":...}`
- 字符编码：UTF-8
- 枚举约定：`PaperStatus`等契约枚举使用小写值；`ReviewAction`固定为`RETURN/PASS`，`ReviewGrade`固定为`EXCELLENT/GOOD/MEDIUM/PASS/FAIL`

论文状态的唯一合法集合是`draft/editing/submitted/reviewing/returned/completed`。

## 已实现接口

### 认证（`/auth`）

| 方法 | URL | 说明 |
|---|---|---|
| POST | `/auth/login` | 用户登录 |
| POST | `/auth/register` | 用户注册 |
| GET | `/auth/colleges` | 获取注册可选学院 |
| POST | `/auth/logout` | 用户登出 |
| GET | `/auth/me` | 获取当前用户 |
| PUT | `/auth/password` | 修改当前用户密码 |

### 学院（`/colleges`）

| 方法 | URL | 说明 |
|---|---|---|
| GET | `/colleges` | 获取学院列表 |
| POST | `/colleges` | 创建学院 |
| PUT | `/colleges/{id}` | 更新学院 |
| DELETE | `/colleges/{id}` | 删除学院 |

### 用户（`/users`）

| 方法 | URL | 说明 |
|---|---|---|
| GET | `/users` | 获取用户列表 |
| GET | `/users/{id}` | 获取用户详情 |
| POST | `/users` | 创建用户 |
| PUT | `/users/{id}` | 更新用户 |
| PUT | `/users/{id}/status` | 启用或冻结用户 |
| PUT | `/users/{id}/password` | 重置用户密码 |
| DELETE | `/users/{id}` | 删除用户 |

### 模板（`/templates`）

| 方法 | URL | 说明 |
|---|---|---|
| GET | `/templates?collegeId=&paperType=&status=` | 按学院、论文类型和状态获取可见模板 |
| GET | `/templates/{id}` | 获取模板详情 |
| POST | `/templates` | 创建模板 |
| PUT | `/templates/{id}` | 更新模板并发布新版本 |
| PATCH | `/templates/{id}/status` | 更新模板状态 |
| GET | `/templates/{id}/versions` | 获取模板版本列表 |
| GET | `/templates/{id}/versions/{ver}` | 获取指定模板版本 |

### 论文（规范路径`/papers`）

| 方法 | URL | 说明 |
|---|---|---|
| POST | `/papers` | 创建论文并绑定当前启用模板版本；课程论文必须选择同学院教师 |
| GET | `/papers` | 获取当前角色可见论文 |
| GET | `/papers/{paperId}` | 获取论文、冻结模板、章节、图片与参考文献 |
| PUT | `/papers/{paperId}` | 使用 `lockVersion` 更新题目 |
| DELETE | `/papers/{paperId}` | 删除本人草稿或退回论文 |
| PUT | `/papers/{paperId}/chapters/{chapterId}` | 保存纯文本兼容字段和 Tiptap `contentJson`，旧版本返回 409 |
| GET | `/papers/{paperId}/preview` | 获取整篇 XHTML、页面配置和图片资源 ID |
| GET | `/papers/{paperId}/export/docx` | 下载模板驱动的真实 DOCX |
| GET | `/papers/{paperId}/export/pdf` | 下载模板驱动的真实 PDF |
| POST | `/papers/submit` | 提交论文并创建快照 |
| GET | `/papers/detail/{paperId}` | 获取论文详情 |
| GET | `/papers/history/{paperId}` | 获取论文时间线 |
| GET | `/papers/annotation/{paperId}` | 获取论文批注 |
| POST | `/papers/annotation` | 新增批注 |
| PUT | `/papers/annotation/{id}` | 更新批注 |
| DELETE | `/papers/annotation/{id}` | 删除批注 |

论文提交快照保存在`sub_snapshot`；论文并发控制使用`paper_paper.lock_version`。提交和批阅事务先获取论文行级写锁，快照版本唯一冲突与乐观锁冲突统一返回HTTP 409的`{code,message,data}`响应。

新增批注时，当前用户ID必须等于`paper_paper.teacher_id`；`rangeStart/rangeEnd/selectedText`必须与当前不可变快照一致，服务端生成`anchorJson`；更新或删除只允许创建者操作。旧`0..0`章节级批注继续兼容。

### 图片与参考文献

| 方法 | URL | 说明 |
|---|---|---|
| POST | `/resources/images` | multipart 上传 PNG/JPEG，最大 5 MiB |
| GET | `/resources?chapterId=` | 获取章节图片 |
| GET | `/resources/{id}/content` | 下载受权限保护的图片内容 |
| DELETE | `/resources/{id}` | 删除未被正文引用的图片 |
| GET/POST | `/papers/{paperId}/references` | 查询/新增参考文献 |
| PUT/DELETE | `/papers/{paperId}/references/{id}` | 更新/删除未被引用的文献 |
| POST | `/papers/{paperId}/references/reorder` | 调整引用顺序并联动正文编号 |

### 批阅（规范路径`/reviews`）

| 方法 | URL | 说明 |
|---|---|---|
| POST | `/reviews` | 批阅论文，操作为`RETURN`或`PASS` |
| GET | `/reviews/pending` | 指定教师的待批阅论文 |
| GET | `/reviews/snapshots/{id}` | 查询有权限的不可变快照 |

批阅必须使用JWT解析出的当前用户身份。当前用户ID必须等于`paper_paper.teacher_id`，否则返回403；客户端传入的身份信息不能替代此检查。

## 已弃用兼容接口

`/api/v1/paper`是`/api/v1/papers`的兼容前缀，仅用于旧客户端迁移。以下两个兼容批阅入口均已弃用：

- `POST /api/v1/paper/review`
- `POST /api/v1/papers/review`

批阅的规范入口仍是`POST /api/v1/reviews`。新客户端必须分别使用论文规范路径`/api/v1/papers`和批阅规范路径`/api/v1/reviews`。

结构化正文使用受白名单校验的 Tiptap JSON；支持段落、三级标题、粗体、对齐、首行缩进、行内图片、网格/三线表和参考文献引用节点。旧纯文本章节会在读取时规范化，已有数据无需一次性迁移。

---

文档版本：v2.0

最后更新：2026-07-17

维护人员：Summer项目组

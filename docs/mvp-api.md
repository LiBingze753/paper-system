# 在线论文系统 MVP API

Base URL：`/api/v1`。除登录、注册和学院选项外，请求均需携带 `Authorization: Bearer <token>`。

统一 JSON 响应：`{"code":0,"message":"success","data":...}`。业务错误的 HTTP 状态与 `code` 一致；并发版本过期返回 409。

## 论文与章节

| 方法 | 路径 | 请求/说明 |
|---|---|---|
| POST | `/papers` | `{title,templateId,teacherId?}`；课程论文必须选择教师 |
| GET | `/papers/teachers` | 当前学生学院的启用教师选项，仅返回 `id/name` |
| GET | `/papers` | 学生仅返回本人论文；教师端使用待批阅接口 |
| GET | `/papers/{id}` | 返回论文、固化章节、章节图片和参考文献 |
| PUT | `/papers/{id}` | `{title,lockVersion}` |
| DELETE | `/papers/{id}` | 仅本人可删除 `draft` 或 `returned` 论文 |
| PUT | `/papers/{paperId}/chapters/{chapterId}` | `{content,lockVersion}`；旧版本返回 409 |

论文创建时绑定模板的当前启用版本，并一次性生成固定章节树。已有论文不会随模板新版本变化。

## 图片资源

| 方法 | 路径 | 请求/说明 |
|---|---|---|
| POST | `/resources/images` | multipart：`paperId`、`chapterId`、`file` |
| GET | `/resources?chapterId={id}` | 查询章节图片 |
| GET | `/resources/{id}/content` | 读取图片二进制 |
| DELETE | `/resources/{id}` | 删除图片 |

只接受 PNG/JPEG，单文件最大 5 MiB。服务端使用 UUID 文件名存储到 `PAPER_STORAGE_DIR`（默认 `./storage`）。

## 参考文献与导出

| 方法 | 路径 | 说明 |
|---|---|---|
| GET/POST | `/papers/{paperId}/references` | 查询或新增参考文献 |
| PUT/DELETE | `/papers/{paperId}/references/{id}` | 修改或删除参考文献 |
| POST | `/papers/{paperId}/references/reorder` | 按 ID 数组重排 |
| GET | `/papers/{paperId}/export/docx` | 同步下载真实 DOCX |

DOCX 为 A4 页面，包含标题、章节正文、各章节图片和参考文献；图片紧随所属章节正文。

## 提交与批阅

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/papers/submit` | `{paperId}`；旧 `contentJson` 可传但会被忽略 |
| GET | `/reviews/pending` | 当前教师获分配的已提交课程论文 |
| GET | `/reviews/snapshots/{id}` | 查询有权限访问的不可变提交快照 |
| POST | `/reviews` | `{paperId,action,comment?,returnReason?,score?,grade?}` |
| GET | `/papers/history/{paperId}` | 查询提交、退回、重提和通过历史 |
| GET/POST | `/papers/annotation/{paperId}`、`/papers/annotation` | 查询或新增批注 |
| PUT/DELETE | `/papers/annotation/{id}` | 仅论文仍为 `submitted` 时可修改或删除本人创建的批注 |

提交快照完全由服务端组装，结构为：

```json
{
  "paper": {},
  "chapters": [
    {"id": 1, "title": "绪论", "content": "...", "resources": [{"id": 1, "contentBase64": "..."}]}
  ],
  "references": []
}
```

提交时会把图片字节以 Base64 固化在快照 JSON 中，因此学生退回后修改或删除实时图片不会改变历史快照。

课程、毕业和项目论文均可提交；创建草稿时教师可选，提交前必须绑定同学院的启用教师。提交后论文只读；指定教师可退回，学生修改后可重新提交；指定教师评分并通过后状态为 `completed`。

## 验证

在仓库根目录运行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify.ps1
```

该命令依次执行后端测试、前端 Vitest 和前端生产构建。

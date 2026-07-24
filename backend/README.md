# paper-gen-backend（角色2功能实现）

按组内已定选型：

| 项 | 选择 |
|----|------|
| 后端 | Spring Boot 3 + Spring Data JPA |
| 数据库 | MySQL 8 |
| 鉴权 | JWT（`Authorization: Bearer <token>`） |
| 角色 | `sys_user.role` = admin / student / teacher |
| 模板 | structure/format JSON，版本不可变 |
| 接口 | `/api/v1/**`，响应 `{code,message,data}` |

## 启动前（必看）

本机需已安装并启动 MySQL（你这边服务名多为 `MySQL92`）。  
启动失败若出现 `Access denied for user 'root'@'localhost'`，说明**密码配置不对**，不是业务代码坏了。

1. 复制本地配置并填入你的 MySQL 密码（该文件已加入 gitignore，不会提交）：
```bash
copy src\main\resources\application-local.yml.example src\main\resources\application-local.yml
```
用记事本打开 `application-local.yml`，把 `password` 改成你安装 MySQL 时设置的 root 密码。

2. 首次切换到Flyway版本时，旧演示数据库需要重建一次（会删除旧演示数据）：

```sql
DROP DATABASE IF EXISTS paper_gen;
CREATE DATABASE paper_gen CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

后续表结构由 `src/main/resources/db/migration/` 自动迁移，禁止手工修改表或改动已提交的迁移脚本。

3. 启动：
```bash
cd backend
./mvnw spring-boot:run
```

也可用环境变量：
```powershell
$env:MYSQL_USER="root"
$env:MYSQL_PASSWORD="你的密码"
$env:JWT_SECRET="至少32字节的随机密钥"
.\mvnw.cmd spring-boot:run
```

服务地址：`http://localhost:8080`

## 演示账号（仅本地开发）

演示账号默认不创建。仅在本地演示时设置`DEMO_DATA_ENABLED=true`，或使用上面的`application-local.yml`示例显式开启；生产环境禁止开启。

| 账号 | 密码 | 角色 |
|------|------|------|
| admin | admin123 | 管理员 |
| student | stu123 | 学生 |
| teacher | tea123 | 教师 |

## 接口速查

```http
POST /api/v1/auth/login
{"username":"admin","password":"admin123"}

GET  /api/v1/auth/me
Authorization: Bearer <token>

GET/POST/PUT/DELETE /api/v1/colleges
GET/POST /api/v1/templates
PUT /api/v1/templates/{id}          # 发布新版本
PATCH /api/v1/templates/{id}/status
GET /api/v1/templates/{id}/versions/{ver}

POST /api/v1/papers/submit
GET  /api/v1/papers/detail/{paperId}
GET  /api/v1/papers/history/{paperId}
GET  /api/v1/papers/annotation/{paperId}
POST /api/v1/papers/annotation
PUT  /api/v1/papers/annotation/{id}
DELETE /api/v1/papers/annotation/{id}

POST /api/v1/reviews
```

学生调用模板列表时，服务端只会返回**本学院且启用**的模板。

论文状态只使用`draft/editing/submitted/reviewing/returned/completed`。论文提交快照保存在`sub_snapshot`，并发版本由`paper_paper.lock_version`维护；提交和批阅先锁定论文行，`(paper_id, version_seq)`唯一约束负责阻断重复快照版本，冲突统一返回HTTP 409。批阅请求必须由论文指定教师发起，即当前登录用户ID必须等于`paper_paper.teacher_id`。

`/api/v1/papers`是论文规范路径，`/api/v1/reviews`是批阅规范路径。`/api/v1/paper`仅作为已弃用的兼容路径保留，旧客户端应迁移到规范路径。

## 规划接口

以下能力尚未实现，不应作为当前联调接口：

- 资源上传与管理（`/api/v1/resources`）
- 参考文献与正文引用（`/api/v1/references`）
- 导出任务（`/api/v1/export`）
- 论文CRUD与章节编辑
- 批阅列表与快照查询

## 给角色3/4的对接

- 规划中的论文创建：读取启用模板的`currentVersion`对应`structure/format`。
- 规划中的导出：按论文保存的版本号调用`GET /api/v1/templates/{id}/versions/{ver}`，不要读取最新版。

## 测试

```powershell
.\mvnw.cmd test
```

测试使用H2的MySQL兼容模式验证Flyway迁移，无需连接本机MySQL。

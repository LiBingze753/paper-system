# 自动部署（push master → 阿里云）

推送到 `master` 后，由服务器上的 Webhook 拉代码、编译前后端并重启。

## 服务器组件

| 项 | 路径 |
|----|------|
| 部署脚本 | `backend/scripts/deploy.sh` |
| Webhook 服务 | `paper-gen-hook.service` → `webhook_deploy.py` |
| Token 配置 | `/opt/paper-gen/deploy-hook.env`（勿提交） |
| 部署日志 | `/opt/paper-gen/logs/deploy.log` |
| 触发地址 | `POST https://<部署域名>/hooks/deploy` |

请求头需带：`X-Gitee-Token: <与服务器相同的 token>`  
只有 `refs/heads/master` 会真正部署。

Token 只保存在服务器权限为 `600` 的环境文件和流水线密钥中，不复制到聊天、日志或仓库。

## Gitee 仓库 Webhook（推荐）

1. 打开仓库 → **管理** → **WebHooks** → 添加
2. URL：`https://<部署域名>/hooks/deploy`
3. 密码 / 签名密钥：使用流水线密钥 `DEPLOY_HOOK_TOKEN`；不要把 token 放在 URL 查询参数中
4. 勾选 **Push**，分支限 `master`（若可配）
5. 保存后点「测试」；服务器日志应出现 `deploy start`

Gitee 默认可能发送 `X-Gitee-Token` 头（值为你填的密码），本 Hook 已兼容。

## 可选：Gitee Go 流水线

见 `.workflow/DeployPipeline.yml`。需在流水线变量中配置 `DEPLOY_HOOK_TOKEN`。若 Go 未开通，仅用上面的 Webhook 即可。

## 手动触发

```bash
curl -X POST http://127.0.0.1/hooks/deploy \
  -H "Content-Type: application/json" \
  -H "X-Gitee-Token: 你的token" \
  -d '{"ref":"refs/heads/master"}'
```

## 运行环境

- Java 17、Node.js 20、MySQL 8、Nginx。
- `PAPER_STORAGE_DIR` 必须是服务用户可写、部署时不会被覆盖的持久化目录。
- `PAPER_CJK_FONT` 指向服务用户可读的中文 TTF/TTC 字体；未配置时 PDF 可生成，但生产中文排版不保证完整。
- `JWT_SECRET` 至少 32 字节；`MYSQL_PASSWORD`、Webhook token 和 smoke 账号只进入服务器/流水线密钥。
- Nginx 将 `/api/` 反向代理至 `127.0.0.1:8080`，其余路径服务 `admin-web/dist` 并回退到 `index.html`。

部署后可用 `scripts/smoke-test.ps1` 验证登录、预览、DOCX/PDF 魔数；如显式加 `-ExerciseWrites`，还会用原内容执行一次结构化章节保存。

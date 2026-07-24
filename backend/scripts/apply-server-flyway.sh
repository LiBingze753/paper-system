#!/usr/bin/env bash
# 在阿里云服务器上执行：切换到 Flyway 统一库 paper_gen 并重建部署。
# 用法：bash backend/scripts/apply-server-flyway.sh
set -euo pipefail

ROOT="${PAPER_GEN_ROOT:-/opt/paper-gen}"
REPO="$ROOT/summer-practical-training"
ENV_FILE="$ROOT/paper-gen.env"
SERVICE_SRC="$REPO/backend/scripts/paper-gen.service"

if [[ ! -d "$REPO" ]]; then
  echo "找不到仓库目录: $REPO" >&2
  exit 1
fi

cd "$REPO"
git fetch origin
git checkout master
git pull --ff-only origin master

if [[ ! -f "$ENV_FILE" ]]; then
  echo "请先创建 $ENV_FILE（可参考 backend/scripts/paper-gen.env.example）" >&2
  exit 1
fi
# shellcheck disable=SC1090
source "$ENV_FILE"

MYSQL_PASS="${MYSQL_PASSWORD:?MYSQL_PASSWORD 未设置}"
MYSQL_USER_NAME="${MYSQL_USER:-paper}"

echo "==> 重建业务库 paper_gen（会清空该库数据）"
sudo mysql -uroot <<SQL
DROP DATABASE IF EXISTS paper_gen;
CREATE DATABASE paper_gen CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON paper_gen.* TO '${MYSQL_USER_NAME}'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "==> 编译后端"
cd "$REPO/backend"
./mvnw -q -DskipTests package

echo "==> 安装 systemd 单元"
sudo cp "$SERVICE_SRC" /etc/systemd/system/paper-gen.service
sudo systemctl daemon-reload
sudo systemctl enable paper-gen
sudo systemctl restart paper-gen
sleep 3
sudo systemctl --no-pager -l status paper-gen | head -n 25

echo "==> 探测登录"
curl -sS -X POST http://127.0.0.1:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}'
echo
echo "完成。若返回 code:0 即成功。"

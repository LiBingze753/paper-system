#!/usr/bin/env bash
# 阿里云一键切换到 Flyway 统一库并启动后端（在服务器上执行）
set -euo pipefail

ROOT=/opt/paper-gen
REPO=$ROOT/summer-practical-training

sudo mkdir -p "$ROOT"
sudo tee "$ROOT/paper-gen.env" >/dev/null <<'EOF'
MYSQL_URL=jdbc:mysql://127.0.0.1:3306/paper_gen?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
MYSQL_USER=paper
MYSQL_PASSWORD=PaperGen@2026
JWT_SECRET=paper-gen-aliyun-jwt-secret-32bytes-min
DEMO_DATA_ENABLED=true
EOF
sudo chmod 600 "$ROOT/paper-gen.env"

# root 可能是 sudo 免密，也可能是 PaperGen@2026
run_mysql() {
  if sudo mysql -uroot "$@" 2>/dev/null; then return 0; fi
  mysql -uroot -p'PaperGen@2026' "$@"
}

run_mysql <<'SQL'
DROP DATABASE IF EXISTS paper_gen;
DROP DATABASE IF EXISTS paper_gen_r2;
CREATE DATABASE paper_gen CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'paper'@'localhost' IDENTIFIED BY 'PaperGen@2026';
ALTER USER 'paper'@'localhost' IDENTIFIED BY 'PaperGen@2026';
GRANT ALL PRIVILEGES ON paper_gen.* TO 'paper'@'localhost';
FLUSH PRIVILEGES;
SQL

if [[ ! -d "$REPO/.git" ]]; then
  sudo mkdir -p "$ROOT"
  sudo chown -R "$(whoami):$(whoami)" "$ROOT"
  git clone git@gitee.com:loong-king/summer-practical-training.git "$REPO" \
    || git clone https://gitee.com/loong-king/summer-practical-training.git "$REPO"
fi

cd "$REPO"
git fetch origin
git checkout master
git pull --ff-only origin master

cd "$REPO/backend"
chmod +x mvnw || true
./mvnw -DskipTests package

RUN_USER="$(whoami)"
sudo tee /etc/systemd/system/paper-gen.service >/dev/null <<EOF
[Unit]
Description=Paper Gen Backend
After=network.target mysqld.service

[Service]
Type=simple
User=${RUN_USER}
WorkingDirectory=${REPO}/backend
EnvironmentFile=${ROOT}/paper-gen.env
ExecStart=/usr/bin/java -jar ${REPO}/backend/target/paper-gen-backend-1.0.0.jar
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF

sudo systemctl daemon-reload
sudo systemctl enable paper-gen
sudo systemctl restart paper-gen
sleep 8
sudo systemctl --no-pager -l status paper-gen | head -n 30

echo '--- login probe ---'
curl -sS -X POST http://127.0.0.1:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}'
echo
echo 'Done. Expect code:0 above.'

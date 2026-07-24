#!/usr/bin/env bash
# 服务器自动部署：拉 master → 打后端 jar → 构建前端 → 重启服务
set -euo pipefail

ROOT="${PAPER_GEN_ROOT:-/opt/paper-gen}"
REPO="${PAPER_GEN_REPO:-$ROOT/summer-practical-training}"
WEB_ROOT="${PAPER_GEN_WEB:-/var/www/paper-gen}"
BRANCH="${DEPLOY_BRANCH:-master}"
LOCK="/tmp/paper-gen-deploy.lock"
LOG_DIR="$ROOT/logs"
mkdir -p "$LOG_DIR"
LOG="$LOG_DIR/deploy.log"

exec 9>"$LOCK"
if ! flock -n 9; then
  echo "$(date '+%F %T') deploy skipped: already running" | tee -a "$LOG"
  exit 75
fi

{
  echo "======== $(date '+%F %T') deploy start ========"
  cd "$REPO"
  git fetch origin
  git checkout "$BRANCH"
  git reset --hard "origin/$BRANCH"

  rm -f "$REPO/backend/src/main/resources/application-local.yml"

  echo "-- backend package --"
  cd "$REPO/backend"
  ./mvnw -q -DskipTests package

  echo "-- frontend build --"
  cd "$REPO/admin-web"
  if [[ -f package-lock.json ]]; then
    npm ci --no-audit --no-fund
  else
    npm install --no-audit --no-fund
  fi
  npm run build

  echo "-- publish frontend --"
  sudo mkdir -p "$WEB_ROOT"
  sudo rm -rf "${WEB_ROOT:?}/"*
  sudo cp -a "$REPO/admin-web/dist/." "$WEB_ROOT/"

  echo "-- restart backend --"
  sudo systemctl restart paper-gen
  ready=0
  for i in $(seq 1 40); do
    st=$(systemctl is-active paper-gen || true)
    if [[ "$st" == "active" ]] && curl -sS -m 2 http://127.0.0.1:8080/api/v1/auth/me >/dev/null 2>&1; then
      ready=1
      echo "backend ready after ${i} checks"
      break
    fi
    if [[ "$st" == "failed" ]]; then
      echo "backend failed to start"
      sudo journalctl -u paper-gen -n 40 --no-pager || true
      exit 1
    fi
    sleep 3
  done
  if [[ "$ready" != "1" ]]; then
    echo "backend did not become ready in time"
    exit 1
  fi

  if [[ -f /etc/nginx/conf.d/paper-gen.conf ]]; then
    sudo nginx -t
    sudo systemctl reload nginx
  fi

  echo "-- smoke --"
  curl -sS -m 8 -o /dev/null -w "home:%{http_code}\n" http://127.0.0.1/ || true
  if [[ -n "${SMOKE_USERNAME:-}" && -n "${SMOKE_PASSWORD:-}" ]]; then
    login_payload=$(python3 -c 'import json,os; print(json.dumps({"username":os.environ["SMOKE_USERNAME"],"password":os.environ["SMOKE_PASSWORD"]}))')
    code=$(curl -sS -m 5 -o /tmp/login.out -w '%{http_code}' -X POST http://127.0.0.1/api/v1/auth/login \
      -H 'Content-Type: application/json' --data-binary "$login_payload" || echo 000)
    [[ "$code" == "200" ]] || { echo "authenticated smoke failed: HTTP $code"; exit 1; }
  else
    echo "SMOKE_USERNAME/SMOKE_PASSWORD not configured; authenticated smoke skipped"
  fi
  echo "======== $(date '+%F %T') deploy done ========"
} 2>&1 | tee -a "$LOG"

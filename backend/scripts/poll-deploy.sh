#!/usr/bin/env bash
# 无 Gitee Webhook 权限时：轮询 origin/master，有新提交则部署
set -euo pipefail

ROOT="${PAPER_GEN_ROOT:-/opt/paper-gen}"
REPO="${PAPER_GEN_REPO:-$ROOT/summer-practical-training}"
BRANCH="${DEPLOY_BRANCH:-master}"
DEPLOY="$REPO/backend/scripts/deploy.sh"
MARKER="$ROOT/.deployed-rev"
LOG="$ROOT/logs/poll.log"
mkdir -p "$ROOT/logs"

cd "$REPO"
git fetch origin "$BRANCH" --quiet
REMOTE=$(git rev-parse "origin/$BRANCH")
LOCAL=$(git rev-parse HEAD)
PREV=""
[[ -f "$MARKER" ]] && PREV=$(cat "$MARKER")

if [[ "$REMOTE" == "$PREV" ]]; then
  # 本地落后时先快进到远程，避免反复触发
  if [[ "$LOCAL" != "$REMOTE" ]]; then
    git checkout "$BRANCH"
    git reset --hard "origin/$BRANCH"
  fi
  exit 0
fi

echo "$(date '+%F %T') new commits: local=$LOCAL remote=$REMOTE prev=$PREV -> deploy" >>"$LOG"
set +e
bash "$DEPLOY"
code=$?
set -e
if [[ "$code" -eq 75 ]]; then
  echo "$(date '+%F %T') deploy busy, will retry next poll" >>"$LOG"
  exit 0
fi
if [[ "$code" -ne 0 ]]; then
  echo "$(date '+%F %T') deploy failed code=$code" >>"$LOG"
  exit "$code"
fi
echo "$REMOTE" >"$MARKER"
echo "$(date '+%F %T') poll deploy finished at $REMOTE" >>"$LOG"

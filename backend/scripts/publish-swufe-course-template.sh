#!/usr/bin/env bash
# 将线上 course 模板发布为西财课程论文结构/排版（在服务器执行）
set -euo pipefail

API="${API_BASE:-http://127.0.0.1:8080/api/v1}"
ADMIN_USER="${ADMIN_USER:-admin}"
ADMIN_PASS="${ADMIN_PASS:-admin123}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PAYLOAD_FILE="${1:-$ROOT/admin-web/public/templates/swufe-course-2025.v2.json}"

if [[ ! -f "$PAYLOAD_FILE" ]]; then
  echo "missing payload: $PAYLOAD_FILE" >&2
  exit 1
fi

export API ADMIN_USER ADMIN_PASS PAYLOAD_FILE
python3 <<'PY'
import json, os, urllib.request

api = os.environ["API"]
user = os.environ["ADMIN_USER"]
password = os.environ["ADMIN_PASS"]
payload = json.load(open(os.environ["PAYLOAD_FILE"], encoding="utf-8"))

def req(method, path, body=None, auth=None):
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if auth:
        headers["Authorization"] = f"Bearer {auth}"
    request = urllib.request.Request(api + path, data=data, method=method, headers=headers)
    with urllib.request.urlopen(request, timeout=30) as resp:
        return json.load(resp)

token = req("POST", "/auth/login", {"username": user, "password": password})["data"]["token"]
templates = req("GET", "/templates", auth=token)["data"]
course = [t for t in templates if t.get("paperType") == "course"]

if not course:
    college_id = req("GET", "/colleges", auth=token)["data"][0]["id"]
    created = req("POST", "/templates", {
        "name": payload["name"],
        "collegeId": college_id,
        "paperType": "course",
        "status": "enabled",
        "structure": payload["structure"],
        "format": payload["format"],
    }, auth=token)
    print("created", created.get("data", created))
else:
    for item in course:
        detail = req("GET", f"/templates/{item['id']}", auth=token)["data"]
        updated = req("PUT", f"/templates/{item['id']}", {
            "name": payload.get("name") or detail.get("name") or "西南财经大学课程论文模板",
            "collegeId": detail["collegeId"],
            "paperType": "course",
            "status": detail.get("status") or "enabled",
            "structure": payload["structure"],
            "format": payload["format"],
        }, auth=token)
        data = updated.get("data") or {}
        print("published", item["id"], data.get("currentVersion") or data.get("name") or "ok")
print("done")
PY

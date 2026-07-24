#!/usr/bin/env python3
"""Gitee push webhook → 触发 deploy.sh（仅 master）。"""
from __future__ import annotations

import json
import os
import subprocess
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

TOKEN = os.environ.get("DEPLOY_HOOK_TOKEN", "").strip()
DEPLOY_SCRIPT = os.environ.get(
    "DEPLOY_SCRIPT",
    "/opt/paper-gen/summer-practical-training/backend/scripts/deploy.sh",
)
BRANCH = os.environ.get("DEPLOY_BRANCH", "master").strip()
HOST = os.environ.get("HOOK_HOST", "127.0.0.1")
PORT = int(os.environ.get("HOOK_PORT", "9099"))


def allowed(headers, query) -> bool:
    if not TOKEN:
        return False
    got = headers.get("X-Gitee-Token") or headers.get("X-Deploy-Token") or ""
    if not got:
        vals = query.get("token") or []
        got = vals[0] if vals else ""
    return got == TOKEN


def ref_is_target(payload: dict) -> bool:
    ref = payload.get("ref") or ""
    if ref == f"refs/heads/{BRANCH}":
        return True
    # Gitee 有时只给 branch 字段
    branch = payload.get("branch") or ""
    return branch == BRANCH


def run_deploy() -> None:
    subprocess.run(["bash", DEPLOY_SCRIPT], check=False)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print(f"[hook] {self.address_string()} - {fmt % args}")

    def _read_json(self):
        length = int(self.headers.get("Content-Length") or 0)
        raw = self.rfile.read(length) if length else b"{}"
        try:
            return json.loads(raw.decode("utf-8") or "{}")
        except json.JSONDecodeError:
            return {}

    def do_GET(self):
        parsed = urlparse(self.path)
        if parsed.path not in ("/health", "/hooks/deploy", "/"):
            self.send_response(404)
            self.end_headers()
            return
        if parsed.path == "/health":
            body = b'{"ok":true}\n'
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        self.send_response(405)
        self.end_headers()

    def do_POST(self):
        parsed = urlparse(self.path)
        if parsed.path not in ("/hooks/deploy", "/"):
            self.send_response(404)
            self.end_headers()
            return
        query = parse_qs(parsed.query)
        if not allowed(self.headers, query):
            self.send_response(401)
            self.end_headers()
            self.wfile.write(b'{"error":"unauthorized"}\n')
            return
        payload = self._read_json()
        if payload and not ref_is_target(payload):
            body = json.dumps({"ignored": True, "ref": payload.get("ref")}).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        threading.Thread(target=run_deploy, daemon=True).start()
        body = b'{"accepted":true,"deploy":"started"}\n'
        self.send_response(202)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


def main():
    if not TOKEN:
        raise SystemExit("DEPLOY_HOOK_TOKEN is required")
    server = ThreadingHTTPServer((HOST, PORT), Handler)
    print(f"deploy hook listening on {HOST}:{PORT}")
    server.serve_forever()


if __name__ == "__main__":
    main()

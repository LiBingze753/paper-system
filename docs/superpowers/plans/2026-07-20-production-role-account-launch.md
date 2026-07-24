# Production Role Account Launch Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Safely enable one hardened production student account and one hardened production teacher account, then prove all three role-specific feature sets through the public server.

**Architecture:** Keep the existing role-based frontend routes and backend authorization unchanged. Use the existing administrator API to update and enable the two base accounts, store generated credentials only in a root-owned server file, and verify the public workflow with the repository acceptance script. All production mutations are preceded by a verified MySQL backup and followed by cleanup of auxiliary acceptance accounts.

**Tech Stack:** PowerShell 5.1, Bash, curl, Python 3, Spring Boot REST API, MySQL 8, systemd, Vue 3, Gitee Git.

## Global Constraints

- Do not modify frontend routes, backend authorization, the paper state machine, or existing API contracts.
- Do not expose generated passwords in Git, command output, application logs, or chat.
- Keep `DEMO_DATA_ENABLED=false` in production.
- Keep default passwords `admin123`, `stu123`, and `tea123` invalid.
- Store the three initial role credentials at `/opt/paper-gen/credentials/initial-role-accounts.txt` with owner and mode `root:root 600`.
- Stop on any unexpected account count, role, college, HTTP status, migration version, or schema drift result.
- Preserve all existing user data, templates, papers, resources, snapshots, reviews, and backups.
- The production host is `admin@47.242.201.63`; SSH uses `C:\Users\34955\.ssh\id_ed25519`.

---

## File Map

- `docs/superpowers/specs/2026-07-20-production-role-account-launch-design.md`: approved behavior and security design.
- `docs/superpowers/plans/2026-07-20-production-role-account-launch.md`: this executable plan.
- `scripts/acceptance-test.ps1`: existing public three-role acceptance workflow; do not modify.
- `scripts/.codex-production-role-launch.sh`: ephemeral local orchestration script created during execution and deleted before handoff; never commit.
- `/opt/paper-gen/credentials/initial-admin.txt`: existing root-only administrator credential source.
- `/opt/paper-gen/credentials/mysql-and-jwt.env`: existing root-only MySQL credential source.
- `/opt/paper-gen/credentials/initial-role-accounts.txt`: new root-only initial role credential handoff.
- `/opt/paper-gen/backups/$STAMP-before-role-launch/database.sql.gz`: new verified database backup, where `$STAMP` is generated at runtime.

### Task 1: Verify the production preconditions and create a backup

**Files:**
- Read: `docs/superpowers/specs/2026-07-20-production-role-account-launch-design.md`
- Create temporarily: `scripts/.codex-production-role-launch.sh`
- Create on server: `/opt/paper-gen/backups/$STAMP-before-role-launch/database.sql.gz`

**Interfaces:**
- Consumes: SSH access, `/opt/paper-gen/credentials/mysql-and-jwt.env`, the production MySQL schema.
- Produces: a gzip-tested database backup and a preflight result containing no secret values.

- [ ] **Step 1: Create the preflight section of the ephemeral Bash script**

```bash
#!/usr/bin/env bash
set -Eeuo pipefail
APP_ROOT=/opt/paper-gen
REPO="$APP_ROOT/summer-practical-training"
PUBLIC_BASE=http://47.242.201.63
STAMP="$(date +%Y%m%d-%H%M%S)"
BACKUP_DIR="$APP_ROOT/backups/$STAMP-before-role-launch"
ROOT_PASSWORD="$(sudo sed -n 's/^MYSQL_ROOT_PASSWORD=//p' "$APP_ROOT/credentials/mysql-and-jwt.env")"
DB_PASSWORD="$(sudo sed -n 's/^MYSQL_APP_PASSWORD=//p' "$APP_ROOT/credentials/mysql-and-jwt.env")"

test "$(systemctl is-active paper-gen)" = active
test "$(systemctl is-active nginx)" = active
test "$(git -C "$REPO" rev-parse HEAD)" = "$(git -C "$REPO" rev-parse origin/master)"
grep -qx 'DEMO_DATA_ENABLED=false' "$APP_ROOT/paper-gen.env"

MYSQL_PWD="$DB_PASSWORD" mysql -upaper -h127.0.0.1 -N -B paper_gen <<'SQL' > /tmp/paper-gen-role-preflight.txt
SELECT CONCAT('FLYWAY=', version) FROM flyway_schema_history WHERE success=1 ORDER BY installed_rank DESC LIMIT 1;
SELECT CONCAT('LEGACY_COLUMNS=', COUNT(*)) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='paper_paper' AND column_name IN ('template_id','version');
SELECT CONCAT('LEGACY_CHECKS=', COUNT(*)) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE() AND table_name='paper_status_log' AND constraint_name IN ('paper_status_log_chk_1','paper_status_log_chk_2');
SELECT CONCAT('BASE_ACCOUNTS=', COUNT(*)) FROM sys_user WHERE username IN ('admin','student','teacher');
SELECT CONCAT('COMPUTER_COLLEGE=', COUNT(*)) FROM sys_college WHERE id=1 AND status='enabled';
SELECT CONCAT('TEMPLATE_TYPES=', COUNT(DISTINCT paper_type)) FROM tm_template WHERE college_id=1 AND status='enabled' AND paper_type IN ('course','graduation','project');
SQL
grep -qx 'FLYWAY=4' /tmp/paper-gen-role-preflight.txt
grep -qx 'LEGACY_COLUMNS=0' /tmp/paper-gen-role-preflight.txt
grep -qx 'LEGACY_CHECKS=0' /tmp/paper-gen-role-preflight.txt
grep -qx 'BASE_ACCOUNTS=3' /tmp/paper-gen-role-preflight.txt
grep -qx 'COMPUTER_COLLEGE=1' /tmp/paper-gen-role-preflight.txt
grep -qx 'TEMPLATE_TYPES=3' /tmp/paper-gen-role-preflight.txt
```

- [ ] **Step 2: Add the verified backup section**

```bash
sudo install -d -m 700 -o root -g root "$BACKUP_DIR"
MYSQL_PWD="$ROOT_PASSWORD" mysqldump -uroot --single-transaction --routines --triggers --events \
  --no-tablespaces paper_gen | gzip -9 | sudo tee "$BACKUP_DIR/database.sql.gz" >/dev/null
sudo chmod 600 "$BACKUP_DIR/database.sql.gz"
sudo gzip -t "$BACKUP_DIR/database.sql.gz"
sudo sha256sum "$BACKUP_DIR/database.sql.gz" | sudo tee "$BACKUP_DIR/SHA256SUMS" >/dev/null
sudo chmod 600 "$BACKUP_DIR/SHA256SUMS"
echo "PREFLIGHT=PASS"
echo "BACKUP_DIR=$BACKUP_DIR"
```

- [ ] **Step 3: Execute the preflight and read its complete output**

Run from the repository root:

```powershell
Get-Content -Raw -Encoding UTF8 scripts/.codex-production-role-launch.sh |
  ssh -i C:\Users\34955\.ssh\id_ed25519 -o BatchMode=yes admin@47.242.201.63 "tr -d '\r' | bash -s -- preflight"
```

Expected: exit code `0`, `PREFLIGHT=PASS`, and a backup directory under `/opt/paper-gen/backups/`.

### Task 2: Harden and enable the initial student and teacher accounts

**Files:**
- Modify temporarily: `scripts/.codex-production-role-launch.sh`
- Create on server: `/opt/paper-gen/credentials/initial-role-accounts.txt`

**Interfaces:**
- Consumes: `admin` credentials from `/opt/paper-gen/credentials/initial-admin.txt`; `GET/PUT /api/v1/users` and `PUT /api/v1/users/{id}/password`.
- Produces: enabled `student` and `teacher` accounts with random passwords, role-correct metadata, and a protected credential file.

- [ ] **Step 1: Add administrator login and exact account validation**

The script must create a mode-700 temporary directory, log in only through loopback, parse the token with Python, call `GET /api/v1/users`, and require exactly one account for each tuple:

```text
admin   -> role admin
student -> role student
teacher -> role teacher
```

If any tuple is absent, duplicated, or has a different role, exit before changing an account.

- [ ] **Step 2: Generate and apply the two new passwords**

```bash
STUDENT_PASSWORD="$(openssl rand -hex 18)"
TEACHER_PASSWORD="$(openssl rand -hex 18)"
```

For the validated IDs, call these APIs with the administrator bearer token and require HTTP 200 after every request:

```json
PUT /api/v1/users/{studentId}
{"name":"系统初始学生","role":"student","collegeId":1,"status":"enabled"}

PUT /api/v1/users/{teacherId}
{"name":"系统初始教师","role":"teacher","collegeId":1,"status":"enabled"}

PUT /api/v1/users/{studentId}/password
{"password":"$STUDENT_PASSWORD"}

PUT /api/v1/users/{teacherId}/password
{"password":"$TEACHER_PASSWORD"}
```

Do not echo request bodies or generated passwords.

- [ ] **Step 3: Atomically install the credential handoff**

Write a mode-600 temporary file containing these exact keys and install it with `sudo install -m 600 -o root -g root`:

```text
SYSTEM_URL=http://47.242.201.63/
ADMIN_USERNAME=admin
ADMIN_PASSWORD=$ADMIN_PASSWORD
STUDENT_USERNAME=student
STUDENT_PASSWORD=$STUDENT_PASSWORD
TEACHER_USERNAME=teacher
TEACHER_PASSWORD=$TEACHER_PASSWORD
GENERATED_AT=$(date --iso-8601=seconds)
```

Target: `/opt/paper-gen/credentials/initial-role-accounts.txt`.

- [ ] **Step 4: Verify the three role logins without printing tokens**

Call `POST /api/v1/auth/login` for all three accounts, require HTTP 200, and parse the returned roles. Expected output:

```text
ROLE_LOGIN_admin=PASS
ROLE_LOGIN_student=PASS
ROLE_LOGIN_teacher=PASS
CREDENTIAL_MODE=root:root:600
```

- [ ] **Step 5: Verify all old default passwords fail**

Call the login endpoint with `admin/admin123`, `student/stu123`, and `teacher/tea123`. Each request must return a non-200 response.

### Task 3: Run the public three-role business acceptance and clean auxiliary users

**Files:**
- Execute: `scripts/acceptance-test.ps1`
- Modify temporarily: `scripts/.codex-production-role-launch.sh`

**Interfaces:**
- Consumes: protected initial role credentials and public base URL `http://47.242.201.63/api/v1`.
- Produces: a completed acceptance paper, two immutable snapshots, review history, and no enabled auxiliary accounts.

- [ ] **Step 1: Load credentials into process-local PowerShell variables**

```powershell
$lines = ssh -i C:\Users\34955\.ssh\id_ed25519 -o BatchMode=yes admin@47.242.201.63 `
  'sudo cat /opt/paper-gen/credentials/initial-role-accounts.txt'
$credentials = @{}
foreach ($line in $lines) {
  $parts = $line -split '=', 2
  if ($parts.Count -eq 2) { $credentials[$parts[0]] = $parts[1] }
}
```

Do not write `$credentials` to output.

- [ ] **Step 2: Execute the existing public acceptance workflow**

```powershell
.\scripts\acceptance-test.ps1 `
  -BaseUrl 'http://47.242.201.63/api/v1' `
  -AdminUsername $credentials.ADMIN_USERNAME `
  -AdminPassword $credentials.ADMIN_PASSWORD `
  -StudentUsername $credentials.STUDENT_USERNAME `
  -StudentPassword $credentials.STUDENT_PASSWORD `
  -TeacherUsername $credentials.TEACHER_USERNAME `
  -TeacherPassword $credentials.TEACHER_PASSWORD `
  -ExerciseWrites
```

Expected: steps 1 through 10 pass and the final line reports a paper ID, two snapshot IDs, and a timeline count of at least 6.

- [ ] **Step 3: Disable any auxiliary account left by a failed or interrupted acceptance run**

Using the administrator API, list all users and set `status=disabled` for non-admin usernames beginning with `accept_`, `acceptance_`, or `codex_`. Do not disable `student` or `teacher` in the successful path.

- [ ] **Step 4: Verify public role-specific routes and backend state**

Require:

```text
GET /                              -> HTTP 200
GET /api/v1/auth/me anonymously   -> HTTP 401
GET current /assets/index-*.js    -> HTTP 200
GET /api/v1/papers as student     -> application code 0
GET /api/v1/reviews/pending as teacher -> application code 0
GET /api/v1/users as admin        -> application code 0
```

Also query MySQL and require `Flyway=4`, zero legacy columns, zero legacy checks, and zero enabled auxiliary accounts.

### Task 4: Integrate documentation and complete the handoff

**Files:**
- Commit: `docs/superpowers/specs/2026-07-20-production-role-account-launch-design.md`
- Commit: `docs/superpowers/plans/2026-07-20-production-role-account-launch.md`
- Delete: `scripts/.codex-production-role-launch.sh`

**Interfaces:**
- Consumes: successful Tasks 1 through 3.
- Produces: clean `master`, synchronized server source, and a secure credential retrieval command for the team leader.

- [ ] **Step 1: Run repository verification**

```powershell
.\scripts\verify.ps1
```

Expected: 108 backend tests, 37 frontend tests, production build, source/API contracts, and whitespace validation pass.

- [ ] **Step 2: Remove the ephemeral orchestration script and verify Git cleanliness**

Delete `scripts/.codex-production-role-launch.sh` with `apply_patch`, then run:

```powershell
git status --short
git diff --check
```

Expected: no uncommitted or untracked files.

- [ ] **Step 3: Push the feature branch, fast-forward `master`, and update the server repository**

```powershell
git push -u origin codex/production-role-launch
git switch master
git pull --ff-only origin master
git merge --ff-only codex/production-role-launch
git push origin master
ssh -i C:\Users\34955\.ssh\id_ed25519 admin@47.242.201.63 `
  'git -C /opt/paper-gen/summer-practical-training pull --ff-only origin master'
```

Expected: local `master`, `origin/master`, and the server repository resolve to the same commit.

- [ ] **Step 4: Deliver access without exposing credentials in chat**

Provide this retrieval command to the team leader:

```powershell
ssh -i C:\Users\34955\.ssh\id_ed25519 admin@47.242.201.63 `
  "sudo cat /opt/paper-gen/credentials/initial-role-accounts.txt"
```

State that the three initial accounts are for acceptance and demonstration only, and that HTTPS remains required before real user data is entered.

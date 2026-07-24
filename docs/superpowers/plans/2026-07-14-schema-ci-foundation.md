# Schema and CI Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Establish a Flyway-managed 13-table schema, shared paper/chapter persistence contract, and repeatable backend/frontend merge checks.

**Architecture:** Flyway owns schema changes while Hibernate validates entity mappings. H2 in MySQL mode verifies migrations and repositories without requiring every developer to run Docker. Gitee Go and a local verification script execute the same Maven and npm gates.

**Tech Stack:** Java 17, Spring Boot 3.3.5, Spring Data JPA, Flyway, MySQL 8, H2 test database, Vue 3, Vite 6, Gitee Go.

## Global Constraints

- API prefix remains `/api/v1` and response fields remain `code`, `message`, `data`.
- Existing role, enable-status, and paper-type enum values remain lowercase.
- Database changes are append-only Flyway migrations after V1.
- Feature code is test-first; configuration is verified by executable build commands.

---

### Task 1: Flyway schema ownership

**Files:**
- Modify: `backend/pom.xml`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/main/java/com/papergen/entity/College.java`
- Modify: `backend/src/main/java/com/papergen/entity/PaperTemplate.java`
- Modify: `backend/src/main/java/com/papergen/entity/TemplateVersion.java`
- Create: `backend/src/main/resources/db/migration/V1__baseline_schema.sql`
- Create: `backend/src/test/java/com/papergen/config/SchemaMigrationTest.java`

**Interfaces:**
- Consumes: current JPA entities and MySQL datasource configuration.
- Produces: the canonical 13-table schema and startup validation contract.

- [ ] **Step 1: Write the failing migration test**

Create a Spring Boot test using an H2 datasource in MySQL mode. Query `DatabaseMetaData` and assert that all 13 canonical table names exist.

- [ ] **Step 2: Run the test to verify RED**

Run: `mvn -Dtest=SchemaMigrationTest test`

Expected: FAIL because H2/Flyway and the migration do not exist.

- [ ] **Step 3: Add Flyway, H2, configuration, migration, and matching table annotations**

Add `flyway-core`, `flyway-mysql`, and test-scoped H2 dependencies. Configure `ddl-auto: validate`, Flyway location `classpath:db/migration`, and create the 13 tables with documented keys and indexes.

- [ ] **Step 4: Run the migration test to verify GREEN**

Run: `mvn -Dtest=SchemaMigrationTest test`

Expected: PASS with 13 canonical tables present.

- [ ] **Step 5: Commit**

```bash
git add backend
git commit -m "feat: establish Flyway schema baseline"
```

### Task 2: Shared paper and chapter persistence contract

**Files:**
- Create: `backend/src/main/java/com/papergen/domain/PaperStatus.java`
- Create: `backend/src/main/java/com/papergen/entity/Paper.java`
- Create: `backend/src/main/java/com/papergen/entity/PaperChapter.java`
- Create: `backend/src/main/java/com/papergen/repository/PaperRepository.java`
- Create: `backend/src/main/java/com/papergen/repository/PaperChapterRepository.java`
- Create: `backend/src/test/java/com/papergen/repository/PaperPersistenceTest.java`

**Interfaces:**
- Consumes: `paper_paper` and `paper_chapter` from Task 1.
- Produces: `PaperRepository`, `PaperChapterRepository`, and `PaperStatus` for members 3—6.

- [ ] **Step 1: Write the failing repository test**

Persist a paper in `DRAFT`, persist a required level-1 chapter, reload both, and assert student/template ownership, order, required flag, and lock version zero.

- [ ] **Step 2: Run the test to verify RED**

Run: `mvn -Dtest=PaperPersistenceTest test`

Expected: test compilation fails because the shared types do not exist.

- [ ] **Step 3: Add the minimal domain, entities, and repositories**

Use explicit column mappings, `@Version` on `Paper.lockVersion`, lifecycle timestamps, and repository query methods scoped by paper/student.

- [ ] **Step 4: Run repository and full backend tests**

Run: `mvn test`

Expected: all tests PASS.

- [ ] **Step 5: Commit**

```bash
git add backend
git commit -m "feat: add shared paper persistence contract"
```

### Task 3: Repeatable merge verification

**Files:**
- Create: `.workflow/PRPipeline.yml`
- Create: `scripts/verify.ps1`
- Modify: `README.md`
- Modify: `backend/README.md`
- Create: `docs/development-contract.md`

**Interfaces:**
- Consumes: Maven backend tests and npm frontend build.
- Produces: one local verification command and one Gitee PR quality gate.

- [ ] **Step 1: Add the verification script and Gitee Go PR workflow**

The backend command is `mvn -B -f backend/pom.xml test`; the frontend commands are `npm ci --prefix admin-web` and `npm run build --prefix admin-web`.

- [ ] **Step 2: Document branch, schema, API, and ownership rules**

Document canonical table names, `/api/v1`, response envelope, module ownership, branch naming, and the requirement that every PR passes both gates.

- [ ] **Step 3: Execute the local verification script**

Run: `powershell -ExecutionPolicy Bypass -File scripts/verify.ps1`

Expected: backend tests PASS and frontend build succeeds.

- [ ] **Step 4: Commit**

```bash
git add .workflow scripts README.md backend/README.md docs
git commit -m "ci: add team verification gate"
```

### Task 4: Final branch verification

**Files:**
- Verify only; no production files added.

**Interfaces:**
- Consumes: Tasks 1—3.
- Produces: a reviewable and pushable `feature/1-schema-ci` branch.

- [ ] **Step 1: Run backend tests**

Run: `mvn -f backend/pom.xml test`

Expected: zero failures and zero errors.

- [ ] **Step 2: Run frontend clean build**

Run: `npm ci --prefix admin-web && npm run build --prefix admin-web`

Expected: Vite build succeeds.

- [ ] **Step 3: Check repository state**

Run: `git diff --check && git status --short`

Expected: no whitespace errors and only intended committed changes.

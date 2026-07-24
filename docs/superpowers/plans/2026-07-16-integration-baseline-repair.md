# Integration Baseline Repair Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restore one deployable database/JPA/API/authorization contract for the existing paper submission and review backend.

**Architecture:** Preserve immutable Flyway V1 and apply reconciliation through V2. Keep `paper_paper.template_version_id` and `lock_version` as the canonical paper references, consolidate submission snapshots into `sub_snapshot`, and centralize paper ownership checks in `PaperService`. Publish plural REST paths while retaining the current singular paths as compatibility aliases.

**Tech Stack:** Java 17, Spring Boot 3.3.5, Spring Data JPA, Spring Security, Flyway, MySQL 8, H2 MySQL mode, JUnit 5, Mockito, Vue 3/Vite verification.

## Global Constraints

- Do not modify `backend/src/main/resources/db/migration/V1__baseline_schema.sql`.
- API responses remain `{code,message,data}` under `/api/v1`.
- JWT remains `Authorization: Bearer <token>`.
- Enum values remain lowercase English except request actions already defined by `ReviewAction`.
- Every behavior change follows red-green-refactor and receives an automated regression test.
- Do not implement student editor, resources, references, export, or new UI in this plan.
- Do not commit local credentials, `backend/target`, `admin-web/node_modules`, or `admin-web/dist`.

---

### Task 1: Reconcile the Flyway schema and JPA mappings

**Files:**
- Create: `backend/src/main/resources/db/migration/V2__repair_integration_contract.sql`
- Modify: `backend/src/test/java/com/papergen/config/SchemaMigrationTest.java`
- Modify: `backend/src/test/java/com/papergen/repository/PaperPersistenceTest.java`
- Modify: `backend/src/main/java/com/papergen/entity/Paper.java`
- Modify: `backend/src/main/java/com/papergen/entity/SubmissionSnapshot.java`
- Modify: `backend/src/main/java/com/papergen/repository/PaperRepository.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperService.java`

**Interfaces:**
- Consumes: immutable V1 schema and existing `PaperService` submission flow.
- Produces: canonical `paper_paper` mapping and `SubmissionSnapshot -> sub_snapshot(version_seq)` mapping used by all later tasks.

- [ ] **Step 1: Extend the migration test so the desired schema is explicit**

Replace the exact-table assertion with canonical presence/absence checks and add column assertions:

```java
@Test
void flywayCreatesCanonicalTeamSchema() throws Exception {
    Set<String> tables = tables();
    assertThat(tables).contains(
            "sys_college", "sys_user", "tm_template", "tm_template_version",
            "paper_paper", "paper_chapter", "res_resource", "ref_reference",
            "ref_citation", "sub_snapshot", "review_record", "annotation",
            "paper_status_log", "exp_export_task", "audit_log");
    assertThat(tables).doesNotContain("sub_submission_snapshot");
}

@Test
void repairedPaperAndSnapshotColumnsExist() throws Exception {
    try (Connection connection = dataSource.getConnection()) {
        assertThat(columns(connection, "paper_paper"))
                .contains("template_version_id", "lock_version", "is_locked", "current_snapshot_id")
                .doesNotContain("template_id", "version");
        assertThat(columns(connection, "sub_snapshot"))
                .contains("paper_id", "version_seq", "content_json", "snapshot_type",
                        "operator_id", "operator_role", "submit_time", "is_current");
    }
}
```

Extract the existing table scan into:

```java
private Set<String> tables() throws Exception {
    Set<String> tables = new HashSet<>();
    try (Connection connection = dataSource.getConnection();
         ResultSet resultSet = connection.getMetaData()
                 .getTables(connection.getCatalog(), connection.getSchema(), "%", new String[]{"TABLE"})) {
        while (resultSet.next()) {
            tables.add(resultSet.getString("TABLE_NAME").toLowerCase());
        }
    }
    tables.remove("flyway_schema_history");
    return tables;
}
```

- [ ] **Step 2: Run the schema test and verify RED**

Run from `backend/` with Java 17:

```powershell
.\mvnw.cmd -B -Dtest=SchemaMigrationTest test
```

Expected: FAIL while loading the context with `Schema-validation: missing column [current_snapshot_id] in table [paper_paper]`.

- [ ] **Step 3: Add the V2 reconciliation migration**

Create `V2__repair_integration_contract.sql` with the complete migration:

```sql
ALTER TABLE paper_paper
    ADD COLUMN is_locked BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE paper_paper
    ADD COLUMN current_snapshot_id BIGINT NULL;

ALTER TABLE sub_snapshot
    CHANGE COLUMN snapshot_json content_json LONGTEXT NOT NULL;

ALTER TABLE sub_snapshot
    ADD COLUMN snapshot_type VARCHAR(32) NOT NULL DEFAULT 'student_submit',
    ADD COLUMN operator_id BIGINT NULL,
    ADD COLUMN operator_role VARCHAR(32) NOT NULL DEFAULT 'student',
    ADD COLUMN submit_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ADD COLUMN is_current BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE sub_snapshot
SET operator_id = teacher_id,
    operator_role = 'teacher',
    submit_time = submitted_at
WHERE operator_id IS NULL;

ALTER TABLE sub_snapshot
    MODIFY COLUMN teacher_id BIGINT NULL;

INSERT INTO sub_snapshot (
    paper_id, version_seq, content_json, snapshot_type,
    operator_id, operator_role, submit_time, is_current, created_at, teacher_id
)
SELECT incoming.paper_id,
       incoming.version_seq,
       incoming.content_json,
       incoming.snapshot_type,
       incoming.operator_id,
       incoming.operator_role,
       incoming.submit_time,
       incoming.is_current,
       incoming.created_at,
       NULL
FROM sub_submission_snapshot incoming
WHERE NOT EXISTS (
    SELECT 1
    FROM sub_snapshot existing
    WHERE existing.paper_id = incoming.paper_id
      AND existing.version_seq = incoming.version_seq
);

DROP TABLE sub_submission_snapshot;

ALTER TABLE paper_paper
    ADD CONSTRAINT fk_paper_current_snapshot
        FOREIGN KEY (current_snapshot_id) REFERENCES sub_snapshot (id) ON DELETE SET NULL;

ALTER TABLE review_record
    ADD CONSTRAINT fk_review_record_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES sub_snapshot (id) ON DELETE CASCADE;
```

- [ ] **Step 4: Align `Paper` and repository mappings**

Delete `templateId`, manual `version`, and their accessors from `Paper.java`. Keep:

```java
@Column(name = "template_version_id", nullable = false)
private Long templateVersionId;

@Version
@Column(name = "lock_version", nullable = false)
private Integer lockVersion;

@Column(name = "is_locked", nullable = false)
private Boolean locked = false;

@Column(name = "current_snapshot_id")
private Long currentSnapshotId;
```

Delete `findByTemplateId(Long templateId)` from `PaperRepository`. In `PaperService`, remove all `paper.setVersion(...)` calls and remove `templateId` and `version` from `toPaperMap`.

- [ ] **Step 5: Align `SubmissionSnapshot` with `sub_snapshot`**

Use this mapping:

```java
@Entity
@Table(name = "sub_snapshot")
public class SubmissionSnapshot {
    // existing id and paperId fields

    @Column(name = "version_seq", nullable = false)
    private Integer version;

    @Column(name = "content_json", nullable = false, columnDefinition = "LONGTEXT")
    private String contentJson;

    // retain snapshotType, operatorId, operatorRole, submitTime, current
}
```

Remove `@JdbcTypeCode(SqlTypes.JSON)` and its Hibernate imports because V1 stores snapshot JSON as `LONGTEXT`.

- [ ] **Step 6: Strengthen the persistence test**

After saving a paper, submit a `SubmissionSnapshot` and assert the canonical fields:

```java
SubmissionSnapshot snapshot = new SubmissionSnapshot();
snapshot.setPaperId(paper.getId());
snapshot.setVersion(1);
snapshot.setContentJson("{\"title\":\"baseline\"}");
snapshot.setSnapshotType(SnapshotType.student_submit);
snapshot.setOperatorId(student.getId());
snapshot.setOperatorRole(OperatorRole.student);
snapshot.setCurrent(true);
snapshot = snapshotRepository.saveAndFlush(snapshot);

assertThat(snapshot.getVersion()).isEqualTo(1);
assertThat(snapshot.getCurrent()).isTrue();
```

Autowire `SubmissionSnapshotRepository` and import `SnapshotType`, `OperatorRole`, and `SubmissionSnapshot`.

- [ ] **Step 7: Run schema and persistence tests and verify GREEN**

```powershell
.\mvnw.cmd -B -Dtest=SchemaMigrationTest,PaperPersistenceTest test
```

Expected: both test classes PASS with zero failures and zero errors.

- [ ] **Step 8: Commit the schema contract**

```powershell
git add backend/src/main/resources/db/migration/V2__repair_integration_contract.sql backend/src/main/java/com/papergen/entity/Paper.java backend/src/main/java/com/papergen/entity/SubmissionSnapshot.java backend/src/main/java/com/papergen/repository/PaperRepository.java backend/src/main/java/com/papergen/service/PaperService.java backend/src/test/java/com/papergen/config/SchemaMigrationTest.java backend/src/test/java/com/papergen/repository/PaperPersistenceTest.java
git commit -m "fix: reconcile paper persistence contract"
```

### Task 2: Enforce assigned-teacher authorization and canonical status transitions

**Files:**
- Modify: `backend/src/test/java/com/papergen/service/PaperServiceTest.java`
- Modify: `backend/src/main/java/com/papergen/service/PaperService.java`
- Modify: `backend/src/main/java/com/papergen/domain/PaperStatus.java`

**Interfaces:**
- Consumes: canonical `Paper.teacherId`, `Paper.locked`, and `PaperStatus`.
- Produces: reusable visibility/review guards and the `submitted -> completed|returned` transition.

- [ ] **Step 1: Write failing assigned-teacher tests**

Add a test helper that authenticates a role and ID, then add:

```java
@Test
void reviewShouldRejectTeacherNotAssignedToPaper() {
    authenticate(99L, UserRole.teacher);
    Paper paper = submittedPaper(1L, 10L, 88L);
    when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));

    PaperReviewRequest req = new PaperReviewRequest();
    req.setPaperId(1L);
    req.setAction(ReviewAction.RETURN);
    req.setReturnReason("需要修改");

    BizException ex = assertThrows(BizException.class, () -> paperService.review(req));
    assertEquals(403, ex.getCode());
}

@Test
void detailShouldRejectTeacherNotAssignedToPaper() {
    authenticate(99L, UserRole.teacher);
    Paper paper = submittedPaper(1L, 10L, 88L);
    when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));

    BizException ex = assertThrows(BizException.class, () -> paperService.detail(1L));
    assertEquals(403, ex.getCode());
}
```

- [ ] **Step 2: Run the two tests and verify RED**

```powershell
.\mvnw.cmd -B -Dtest=PaperServiceTest#reviewShouldRejectTeacherNotAssignedToPaper+detailShouldRejectTeacherNotAssignedToPaper test
```

Expected: FAIL because the current service permits every teacher.

- [ ] **Step 3: Add one assigned-teacher guard and reuse it**

Add:

```java
private void requireAssignedTeacher(Paper paper, LoginUser user) {
    if (user.getRole() != UserRole.teacher
            || paper.getTeacherId() == null
            || !user.getId().equals(paper.getTeacherId())) {
        throw new BizException(403, "非论文指定教师，无权操作");
    }
}
```

Call it at the start of `review` and `addAnnotation`. Change the teacher branch of `isPaperVisible` to:

```java
if (user.getRole() == UserRole.teacher) {
    return paper.getTeacherId() != null && user.getId().equals(paper.getTeacherId());
}
```

- [ ] **Step 4: Run the assigned-teacher tests and verify GREEN**

Run the command from Step 2. Expected: PASS.

- [ ] **Step 5: Write the failing completion-state test**

```java
@Test
void passShouldCompleteAndKeepPaperLocked() {
    authenticate(88L, UserRole.teacher);
    Paper paper = submittedPaper(1L, 10L, 88L);
    SubmissionSnapshot snapshot = new SubmissionSnapshot();
    snapshot.setId(2L);
    when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
    when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));
    when(reviewRecordRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(paperRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(statusLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    PaperReviewRequest req = new PaperReviewRequest();
    req.setPaperId(1L);
    req.setAction(ReviewAction.PASS);
    req.setScore(new BigDecimal("90"));
    req.setGrade(ReviewGrade.A);

    ReviewRecord result = paperService.review(req);

    assertEquals(PaperStatus.completed, result.getToStatus());
    assertEquals(PaperStatus.completed, paper.getStatus());
    assertTrue(paper.getLocked());
}
```

- [ ] **Step 6: Run the completion test and verify RED**

```powershell
.\mvnw.cmd -B -Dtest=PaperServiceTest#passShouldCompleteAndKeepPaperLocked test
```

Expected: FAIL because the current service returns `approved`.

- [ ] **Step 7: Implement the canonical transition**

Delete `approved` from `PaperStatus`. In `PaperService.review`, replace the PASS target with:

```java
PaperStatus nextStatus = req.getAction() == ReviewAction.RETURN
        ? PaperStatus.returned
        : PaperStatus.completed;
```

In `submit`, set `paper.setSubmittedAt(Instant.now())` and retain `paper.setLocked(true)`. On RETURN retain `paper.setLocked(false)`.

- [ ] **Step 8: Run all service tests and verify GREEN**

```powershell
.\mvnw.cmd -B -Dtest=PaperServiceTest test
```

Expected: all `PaperServiceTest` tests PASS.

- [ ] **Step 9: Commit authorization and state fixes**

```powershell
git add backend/src/main/java/com/papergen/domain/PaperStatus.java backend/src/main/java/com/papergen/service/PaperService.java backend/src/test/java/com/papergen/service/PaperServiceTest.java
git commit -m "fix: enforce assigned teacher review workflow"
```

### Task 3: Publish canonical REST paths with compatibility aliases

**Files:**
- Modify: `backend/src/main/java/com/papergen/controller/PaperController.java`
- Create: `backend/src/main/java/com/papergen/controller/ReviewController.java`
- Create: `backend/src/test/java/com/papergen/controller/PaperContractMvcTest.java`

**Interfaces:**
- Consumes: `PaperService.submit`, `review`, `detail`, `timeline`, and annotation methods.
- Produces: canonical `/api/v1/papers/**` and `/api/v1/reviews` endpoints plus existing `/api/v1/paper/**` aliases.

- [ ] **Step 1: Write failing MVC contract tests**

Create a `@WebMvcTest` using mocked `PaperService`, JWT filter exclusion or authenticated `@WithMockUser`, and assertions for:

```java
mockMvc.perform(get("/api/v1/papers/detail/1").with(user("student").roles("student")))
        .andExpect(status().isOk());

mockMvc.perform(get("/api/v1/paper/detail/1").with(user("student").roles("student")))
        .andExpect(status().isOk());

mockMvc.perform(post("/api/v1/reviews")
        .with(user("teacher").roles("teacher"))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"paperId\":1,\"action\":\"RETURN\",\"returnReason\":\"修改\"}"))
        .andExpect(status().isOk());
```

Stub `paperService.detail(1L)` with an empty `PaperDetailResponse` and `paperService.review(any())` with a `ReviewRecord`.

- [ ] **Step 2: Run the MVC tests and verify RED**

```powershell
.\mvnw.cmd -B -Dtest=PaperContractMvcTest test
```

Expected: `/api/v1/papers/**` and `/api/v1/reviews` return 404 before controllers are changed.

- [ ] **Step 3: Add the canonical paper alias**

Change the controller declaration to:

```java
@RestController
@RequestMapping({"/api/v1/papers", "/api/v1/paper"})
public class PaperController {
```

Retain the current compatibility methods. Mark the compatibility `review` method with `@Deprecated` and a comment that `/api/v1/reviews` is canonical.

- [ ] **Step 4: Add the canonical review controller**

Create:

```java
@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewController {
    private final PaperService paperService;

    public ReviewController(PaperService paperService) {
        this.paperService = paperService;
    }

    @PostMapping
    public ApiResponse<ReviewRecord> review(@Valid @RequestBody PaperReviewRequest request) {
        return ApiResponse.ok(paperService.review(request));
    }
}
```

- [ ] **Step 5: Run MVC and security tests and verify GREEN**

```powershell
.\mvnw.cmd -B -Dtest=PaperContractMvcTest,SecurityConfigMvcTest test
```

Expected: canonical and compatibility paths PASS and unauthenticated requests remain 401.

- [ ] **Step 6: Commit the REST contract**

```powershell
git add backend/src/main/java/com/papergen/controller/PaperController.java backend/src/main/java/com/papergen/controller/ReviewController.java backend/src/test/java/com/papergen/controller/PaperContractMvcTest.java
git commit -m "feat: publish canonical paper review routes"
```

### Task 4: Synchronize documentation and run the full verification gate

**Files:**
- Modify: `docs/development-contract.md`
- Modify: `docs/api_summary.md`
- Modify: `backend/README.md`
- Modify: `README.md`

**Interfaces:**
- Consumes: the passing schema, service, and MVC contracts from Tasks 1-3.
- Produces: one documented source of truth and a verified integration baseline.

- [ ] **Step 1: Update the public contract**

Document exactly these decisions:

```text
PaperStatus: draft/editing/submitted/reviewing/returned/completed
Canonical paper API: /api/v1/papers
Canonical review API: /api/v1/reviews
Compatibility API: /api/v1/paper (deprecated)
Snapshot table: sub_snapshot
Concurrency: paper_paper.lock_version
Assigned-teacher check: current user ID must equal paper_paper.teacher_id
```

Remove documentation claims for unimplemented resource, reference, export, paper CRUD, and review-list endpoints from the “implemented” API table. Move them into a clearly labelled “planned interfaces” section.

- [ ] **Step 2: Verify documentation has no stale contract values**

Run:

```powershell
Get-ChildItem README.md,backend\README.md,docs\*.md -File |
  Select-String -Pattern 'approved','sub_submission_snapshot','POST /api/v1/paper/review'
```

Expected: no unlabelled references to `approved` or `sub_submission_snapshot`; the old review path may appear only under compatibility documentation.

- [ ] **Step 3: Run the complete backend suite**

```powershell
Set-Location backend
.\mvnw.cmd -B test
```

Expected: zero failures and zero errors across all test classes.

- [ ] **Step 4: Run the frontend clean install and production build**

```powershell
Set-Location ..\admin-web
npm.cmd ci
npm.cmd run build
```

Expected: both commands exit 0. The existing bundle-size warning is non-blocking for this backend baseline plan.

- [ ] **Step 5: Run the repository verification script from the root**

```powershell
Set-Location ..
powershell -ExecutionPolicy Bypass -File scripts\verify.ps1
```

Expected: final line `==> Verification passed`.

- [ ] **Step 6: Confirm only intended files changed**

```powershell
git status --short
git diff --check
```

Expected: only the four documentation files are pending, no build products or credentials are tracked, and `git diff --check` prints nothing.

- [ ] **Step 7: Commit documentation**

```powershell
git add README.md backend/README.md docs/development-contract.md docs/api_summary.md
git commit -m "docs: align integration baseline contract"
```

## Self-review result

- Spec coverage: database/JPA reconciliation, snapshot consolidation, status transitions, assigned-teacher authorization, route compatibility, documentation, and verification are covered.
- Out-of-scope confirmation: editor, resources, references, export, and new UI remain separate future plans.
- Type consistency: `SubmissionSnapshot.version` maps to `version_seq`; paper concurrency uses only `lockVersion`; PASS produces `PaperStatus.completed`.
- Placeholder scan: the plan contains no unresolved implementation placeholders.

package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.SnapshotSelectionVerifier;
import com.papergen.document.CoursePaperComplianceValidator;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.ReviewAction;
import com.papergen.domain.ReviewGrade;
import com.papergen.domain.UserRole;
import com.papergen.dto.AnnotationCreateRequest;
import com.papergen.dto.AnnotationUpdateRequest;
import com.papergen.dto.PaperReviewRequest;
import com.papergen.dto.PaperSubmitRequest;
import com.papergen.entity.Annotation;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.ReviewRecord;
import com.papergen.entity.SubmissionSnapshot;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.AnnotationRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.PaperStatusLogRepository;
import com.papergen.repository.ReviewRecordRepository;
import com.papergen.repository.SubmissionSnapshotRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

class PaperServiceTest {

    private PaperRepository paperRepository;
    private SubmissionSnapshotRepository snapshotRepository;
    private AnnotationRepository annotationRepository;
    private ReviewRecordRepository reviewRecordRepository;
    private PaperStatusLogRepository statusLogRepository;
    private PaperTemplateRepository templateRepository;
    private TemplateVersionRepository templateVersionRepository;
    private PaperSnapshotAssembler snapshotAssembler;
    private PaperService paperService;

    @BeforeEach
    void setUp() {
        paperRepository = mock(PaperRepository.class);
        snapshotRepository = mock(SubmissionSnapshotRepository.class);
        annotationRepository = mock(AnnotationRepository.class);
        reviewRecordRepository = mock(ReviewRecordRepository.class);
        statusLogRepository = mock(PaperStatusLogRepository.class);
        templateRepository = mock(PaperTemplateRepository.class);
        templateVersionRepository = mock(TemplateVersionRepository.class);
        snapshotAssembler = mock(PaperSnapshotAssembler.class);
        paperService = new PaperService(
                paperRepository,
                snapshotRepository,
                annotationRepository,
                reviewRecordRepository,
                statusLogRepository,
                new ObjectMapper(),
                templateRepository,
                templateVersionRepository,
                snapshotAssembler,
                new SnapshotSelectionVerifier(new ObjectMapper()),
                new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper()))
        );

        authenticate(99L, UserRole.student);
    }

    private void authenticate(Long id, UserRole role) {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(id);
        loginUser.setRole(role);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                loginUser,
                null,
                loginUser.authorities()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Paper submittedPaper(Long id, Long studentId, Long teacherId) {
        Paper paper = new Paper();
        paper.setId(id);
        paper.setStatus(PaperStatus.submitted);
        paper.setStudentId(studentId);
        paper.setTeacherId(teacherId);
        paper.setLocked(true);
        return paper;
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reviewShouldRejectPassWithoutGradeAndScore() {
        Paper paper = submittedPaper(1L, 10L, 10L);
        authenticate(10L, UserRole.teacher);

        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setId(2L);

        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));
        when(reviewRecordRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaperReviewRequest req = new PaperReviewRequest();
        req.setPaperId(1L);
        req.setAction(ReviewAction.PASS);
        req.setComment("Please review");

        BizException ex = assertThrows(BizException.class, () -> paperService.review(req));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("评审等级"));
    }

    @Test
    void reviewShouldRecordStatusTransitionAndSummary() {
        Paper paper = submittedPaper(1L, 10L, 10L);
        authenticate(10L, UserRole.teacher);

        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setId(2L);

        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));
        when(paperRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewRecordRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(statusLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaperReviewRequest req = new PaperReviewRequest();
        req.setPaperId(1L);
        req.setAction(ReviewAction.RETURN);
        req.setReturnReason("请补充引言");
        req.setComment("整体方向正确");

        ReviewRecord reviewRecord = paperService.review(req);

        assertNotNull(reviewRecord);
        assertEquals(PaperStatus.submitted, reviewRecord.getFromStatus());
        assertEquals(PaperStatus.returned, reviewRecord.getToStatus());
        assertTrue(reviewRecord.getSummary().contains("退回"));
        assertTrue(reviewRecord.getSummary().contains("请补充引言"));
    }

    @Test
    void reviewShouldRejectTeacherNotAssignedToPaper() {
        authenticate(99L, UserRole.teacher);
        Paper paper = submittedPaper(1L, 10L, 88L);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));

        PaperReviewRequest req = new PaperReviewRequest();
        req.setPaperId(1L);
        req.setAction(ReviewAction.RETURN);
        req.setReturnReason("Needs changes");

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

    @Test
    void addAnnotationShouldRejectTeacherNotAssignedToPaper() {
        authenticate(99L, UserRole.teacher);
        Paper paper = submittedPaper(1L, 10L, 88L);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));

        AnnotationCreateRequest req = new AnnotationCreateRequest();
        req.setPaperId(1L);
        req.setChapterId("introduction");
        req.setRangeStart(0);
        req.setRangeEnd(5);
        req.setContent("Clarify this sentence");

        BizException ex = assertThrows(BizException.class, () -> paperService.addAnnotation(req));
        assertEquals(403, ex.getCode());
    }

    @Test
    void passShouldCompleteAndKeepPaperLocked() {
        authenticate(88L, UserRole.teacher);
        Paper paper = submittedPaper(1L, 10L, 88L);
        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setId(2L);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));
        when(reviewRecordRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(paperRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(statusLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaperReviewRequest req = new PaperReviewRequest();
        req.setPaperId(1L);
        req.setAction(ReviewAction.PASS);
        req.setScore(new BigDecimal("90"));
        req.setGrade(ReviewGrade.EXCELLENT);

        ReviewRecord result = paperService.review(req);

        assertEquals(PaperStatus.completed, result.getToStatus());
        assertEquals(PaperStatus.completed, paper.getStatus());
        assertTrue(paper.getLocked());
    }

    @Test
    void submitShouldSetSubmittedStatusTimestampAndLockPaper() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStatus(PaperStatus.draft);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.course);
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of("paper", Map.of("id", 1L)));
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.empty());
        when(snapshotRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(paperRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(statusLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);

        paperService.submit(req);

        assertEquals(PaperStatus.submitted, paper.getStatus());
        assertNotNull(paper.getSubmittedAt());
        assertTrue(paper.getLocked());
    }

    @Test
    void submitShouldRejectDuplicateSubmissionWithSameContent() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStatus(PaperStatus.returned);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.course);

        LoginUser loginUser = new LoginUser();
        loginUser.setId(10L);
        loginUser.setRole(UserRole.student);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                loginUser,
                null,
                loginUser.authorities()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setId(2L);
        snapshot.setVersion(1);
        snapshot.setCurrent(true);
        snapshot.setContentJson("{\"title\":\"same\"}");
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of("title", "same"));

        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);
        req.setContentJson("{\"title\":\"same\"}");

        BizException ex = assertThrows(BizException.class, () -> paperService.submit(req));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("重复"));
    }

    @Test
    void submitShouldTranslateSnapshotVersionConflictToBusinessConflict() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStatus(PaperStatus.draft);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.course);
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of("title", "concurrent submission"));
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.empty());
        when(snapshotRepository.saveAndFlush(any())).thenThrow(
                new DataIntegrityViolationException("Duplicate entry for key 'uk_snapshot_version'"));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);
        req.setContentJson("{\"title\":\"concurrent submission\"}");

        BizException ex = assertThrows(BizException.class, () -> paperService.submit(req));
        assertEquals(409, ex.getCode());
    }

    @Test
    void submitReadsPaperThroughSerializedRepositoryContract() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStatus(PaperStatus.draft);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setLocked(false);

        PaperRepository lockingRepository = mock(PaperRepository.class, invocation -> {
            String methodName = invocation.getMethod().getName();
            if (methodName.equals("findById") || methodName.equals("findByIdForUpdate")) {
                return Optional.of(paper);
            }
            return Answers.RETURNS_DEFAULTS.answer(invocation);
        });
        SubmissionSnapshotRepository savingSnapshotRepository = mock(
                SubmissionSnapshotRepository.class,
                invocation -> {
                    if (invocation.getMethod().getName().startsWith("save")) {
                        SubmissionSnapshot snapshot = invocation.getArgument(0);
                        snapshot.setId(99L);
                        return snapshot;
                    }
                    if (invocation.getMethod().getName().equals("findByPaperIdAndCurrentTrue")) {
                        return Optional.empty();
                    }
                    return Answers.RETURNS_DEFAULTS.answer(invocation);
                });
        PaperService lockingService = new PaperService(
                lockingRepository,
                savingSnapshotRepository,
                annotationRepository,
                reviewRecordRepository,
                statusLogRepository,
                new ObjectMapper(),
                templateRepository,
                templateVersionRepository,
                snapshotAssembler,
                new SnapshotSelectionVerifier(new ObjectMapper()),
                new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper())));

        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.course);
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of("title", "serialized"));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);
        req.setContentJson("{\"title\":\"serialized\"}");

        lockingService.submit(req);

        assertTrue(mockingDetails(lockingRepository).getInvocations().stream()
                .anyMatch(invocation -> invocation.getMethod().getName().equals("findByIdForUpdate")));
        assertTrue(mockingDetails(lockingRepository).getInvocations().stream()
                .noneMatch(invocation -> invocation.getMethod().getName().equals("findById")));
    }

    @Test
    void submitShouldBuildSnapshotOnServerAndIgnoreLegacyContentJson() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.course);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.empty());
        when(snapshotRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of(
                "paper", Map.of("id", 1L),
                "chapters", java.util.List.of(),
                "references", java.util.List.of()));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);
        req.setContentJson("{\"tampered\":true}");

        SubmissionSnapshot snapshot = paperService.submit(req);

        verify(snapshotAssembler).assembleForSnapshot(1L);
        assertTrue(snapshot.getContentJson().contains("chapters"));
        assertTrue(!snapshot.getContentJson().contains("tampered"));
    }

    @Test
    void submitRejectsIncompleteFormalCourseSnapshotBeforeSaving() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(99L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of(
                "paper", Map.of("paperType", PaperType.course, "templateVersion", "swufe-course-2026.1"),
                "template", Map.of("version", "swufe-course-2026.1"),
                "chapters", java.util.List.of()));
        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);
        req.setContentJson("{\"courseName\":\"client-value\"}");

        BizException error = assertThrows(BizException.class, () -> paperService.submit(req));

        assertEquals(422, error.getCode());
        verify(snapshotRepository, never()).saveAndFlush(any());
        verify(paperRepository, never()).save(any());
    }

    @Test
    void submitRejectsFormalCourseSnapshotMissingSystemIdentity() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(99L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(formalCourseSnapshotMissingIdentity());
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.empty());
        when(snapshotRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            SubmissionSnapshot snapshot = invocation.getArgument(0);
            snapshot.setId(2L);
            return snapshot;
        });
        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);

        BizException error = assertThrows(BizException.class, () -> paperService.submit(req));

        assertEquals(422, error.getCode());
        assertTrue(error.getMessage().contains("\u5b66\u751f\u59d3\u540d"));
        assertTrue(error.getMessage().contains("\u5b66\u9662"));
        verify(snapshotRepository, never()).saveAndFlush(any());
    }

    @Test
    void submitShouldAllowProjectPaper() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        stubPaperType(7L, PaperType.project);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.empty());
        when(snapshotRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(snapshotAssembler.assembleForSnapshot(1L)).thenReturn(Map.of("paper", Map.of("id", 1L)));
        when(paperRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(statusLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);

        paperService.submit(req);

        assertEquals(PaperStatus.submitted, paper.getStatus());
    }

    @Test
    void submitShouldRejectPaperWithoutTeacherBeforeBuildingSnapshot() {
        authenticate(10L, UserRole.student);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setTemplateVersionId(7L);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        PaperSubmitRequest req = new PaperSubmitRequest();
        req.setPaperId(1L);

        BizException ex = assertThrows(BizException.class, () -> paperService.submit(req));

        assertEquals(400, ex.getCode());
        verify(snapshotAssembler, never()).assembleForSnapshot(1L);
    }

    @Test
    void pendingShouldReturnOnlyPapersAssignedToCurrentTeacher() {
        authenticate(88L, UserRole.teacher);
        Paper assigned = submittedPaper(1L, 10L, 88L);
        when(paperRepository.findByTeacherIdAndStatusOrderBySubmittedAtAsc(88L, PaperStatus.submitted))
                .thenReturn(java.util.List.of(assigned));

        java.util.List<Map<String, Object>> result = paperService.pendingReviews();

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).get("id"));
    }

    @Test
    void snapshotShouldRejectUnassignedTeacher() {
        authenticate(99L, UserRole.teacher);
        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setId(5L);
        snapshot.setPaperId(1L);
        Paper paper = submittedPaper(1L, 10L, 88L);
        when(snapshotRepository.findById(5L)).thenReturn(Optional.of(snapshot));
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));

        BizException ex = assertThrows(BizException.class, () -> paperService.snapshot(5L));

        assertEquals(403, ex.getCode());
    }

    @Test
    void addAnnotationShouldRejectDraftEvenForAssignedTeacher() {
        authenticate(88L, UserRole.teacher);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.draft);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        AnnotationCreateRequest req = new AnnotationCreateRequest();
        req.setPaperId(1L);
        req.setChapterId("2");
        req.setRangeStart(0);
        req.setRangeEnd(0);
        req.setContent("不应写入草稿");

        BizException ex = assertThrows(BizException.class, () -> paperService.addAnnotation(req));

        assertEquals(400, ex.getCode());
    }

    @Test
    void oldSnapshotAnnotationStaysFrozenAfterResubmission() {
        authenticate(88L, UserRole.teacher);
        Annotation annotation = new Annotation();
        annotation.setId(9L);
        annotation.setPaperId(1L);
        annotation.setCreatorId(88L);
        annotation.setSnapshotVersion(1);
        Paper paper = submittedPaper(1L, 10L, 88L);
        SubmissionSnapshot current = new SubmissionSnapshot();
        current.setVersion(2);
        when(annotationRepository.findById(9L)).thenReturn(Optional.of(annotation));
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(current));
        AnnotationUpdateRequest request = new AnnotationUpdateRequest();
        request.setContent("attempt to rewrite old feedback");

        BizException ex = assertThrows(BizException.class,
                () -> paperService.updateAnnotation(9L, request));

        assertEquals(400, ex.getCode());
    }

    @Test
    void timelineShouldExposeTeacherCommentToPaperOwner() {
        authenticate(10L, UserRole.student);
        Paper paper = submittedPaper(1L, 10L, 88L);
        ReviewRecord review = new ReviewRecord();
        review.setPaperId(1L);
        review.setSnapshotId(5L);
        review.setTeacherId(88L);
        review.setAction(ReviewAction.RETURN);
        review.setComment("请补充实验数据与结论分析");
        review.setReturnReason("论证不充分");
        review.setFromStatus(PaperStatus.submitted);
        review.setToStatus(PaperStatus.returned);
        review.setCreatedAt(Instant.parse("2026-07-17T00:00:00Z"));
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(snapshotRepository.findByPaperIdOrderByVersionDesc(1L)).thenReturn(java.util.List.of());
        when(reviewRecordRepository.findByPaperIdOrderByCreatedAtDesc(1L)).thenReturn(java.util.List.of(review));
        when(statusLogRepository.findByPaperIdOrderByCreatedAtDesc(1L)).thenReturn(java.util.List.of());

        java.util.List<Map<String, Object>> timeline = paperService.timeline(1L);

        assertEquals("请补充实验数据与结论分析", timeline.get(0).get("comment"));
    }

    private void stubPaperType(Long versionId, PaperType type) {
        TemplateVersion version = new TemplateVersion();
        version.setId(versionId);
        version.setTemplateId(3L);
        PaperTemplate template = new PaperTemplate();
        template.setId(3L);
        template.setPaperType(type);
        when(templateVersionRepository.findById(versionId)).thenReturn(Optional.of(version));
        when(templateRepository.findById(3L)).thenReturn(Optional.of(template));
    }

    private Map<String, Object> formalCourseSnapshotMissingIdentity() {
        Map<String, Object> paper = new java.util.LinkedHashMap<>();
        paper.put("paperType", PaperType.course);
        paper.put("templateVersion", "swufe-course-2026.1");
        paper.put("title", "title");
        paper.put("studentNumber", "20250001");
        paper.put("gradeName", "2025");
        paper.put("majorName", "major");
        paper.put("courseName", "Java");
        paper.put("academicYear", "2025-2026");
        paper.put("semester", "Spring");
        java.util.List<Map<String, Object>> chapters = new java.util.ArrayList<>();
        for (String key : CoursePaperComplianceValidator.REQUIRED_SECTION_KEYS) {
            chapters.add(Map.of(
                    "sectionKey", key,
                    "editable", true,
                    "contentJson", "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"body\"}]}]}"));
        }
        return Map.of(
                "paper", paper,
                "template", Map.of("version", "swufe-course-2026.1"),
                "chapters", chapters);
    }
}

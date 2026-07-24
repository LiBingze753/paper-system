package com.papergen.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.SnapshotSelectionVerifier;
import com.papergen.document.CoursePaperComplianceValidator;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.AnnotationStatus;
import com.papergen.domain.OperatorRole;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.ReviewAction;
import com.papergen.domain.ReviewGrade;
import com.papergen.domain.SnapshotType;
import com.papergen.domain.UserRole;
import com.papergen.dto.AnnotationCreateRequest;
import com.papergen.dto.AnnotationUpdateRequest;
import com.papergen.dto.PaperDetailResponse;
import com.papergen.dto.PaperReviewRequest;
import com.papergen.dto.PaperSubmitRequest;
import com.papergen.entity.Annotation;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperStatusLog;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.ReviewRecord;
import com.papergen.entity.SubmissionSnapshot;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.AnnotationRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperStatusLogRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.ReviewRecordRepository;
import com.papergen.repository.SubmissionSnapshotRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class PaperService {
    private final PaperRepository paperRepository;
    private final SubmissionSnapshotRepository snapshotRepository;
    private final AnnotationRepository annotationRepository;
    private final ReviewRecordRepository reviewRecordRepository;
    private final PaperStatusLogRepository statusLogRepository;
    private final ObjectMapper objectMapper;
    private final PaperTemplateRepository templateRepository;
    private final TemplateVersionRepository templateVersionRepository;
    private final PaperSnapshotAssembler snapshotAssembler;
    private final SnapshotSelectionVerifier selectionVerifier;
    private final CoursePaperComplianceValidator complianceValidator;

    @Autowired
    public PaperService(PaperRepository paperRepository,
                        SubmissionSnapshotRepository snapshotRepository,
                        AnnotationRepository annotationRepository,
                        ReviewRecordRepository reviewRecordRepository,
                        PaperStatusLogRepository statusLogRepository,
                        ObjectMapper objectMapper,
                        PaperTemplateRepository templateRepository,
                        TemplateVersionRepository templateVersionRepository,
                        PaperSnapshotAssembler snapshotAssembler,
                        SnapshotSelectionVerifier selectionVerifier,
                        CoursePaperComplianceValidator complianceValidator) {
        this.paperRepository = paperRepository;
        this.snapshotRepository = snapshotRepository;
        this.annotationRepository = annotationRepository;
        this.reviewRecordRepository = reviewRecordRepository;
        this.statusLogRepository = statusLogRepository;
        this.objectMapper = objectMapper;
        this.templateRepository = templateRepository;
        this.templateVersionRepository = templateVersionRepository;
        this.snapshotAssembler = snapshotAssembler;
        this.selectionVerifier = selectionVerifier;
        this.complianceValidator = complianceValidator;
    }

    PaperService(PaperRepository paperRepository,
                 SubmissionSnapshotRepository snapshotRepository,
                 AnnotationRepository annotationRepository,
                 ReviewRecordRepository reviewRecordRepository,
                 PaperStatusLogRepository statusLogRepository,
                 ObjectMapper objectMapper,
                 PaperTemplateRepository templateRepository,
                 TemplateVersionRepository templateVersionRepository,
                 PaperSnapshotAssembler snapshotAssembler,
                 SnapshotSelectionVerifier selectionVerifier) {
        this(paperRepository, snapshotRepository, annotationRepository, reviewRecordRepository, statusLogRepository,
                objectMapper, templateRepository, templateVersionRepository, snapshotAssembler, selectionVerifier,
                new CoursePaperComplianceValidator(new RichDocumentCodec(objectMapper)));
    }

    @Transactional
    public SubmissionSnapshot submit(PaperSubmitRequest req) {
        Paper paper = paperRepository.findByIdForUpdate(req.getPaperId())
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (!login.getId().equals(paper.getStudentId())) {
            throw new BizException(403, "非论文所属学生");
        }
        if (Boolean.TRUE.equals(paper.getLocked())) {
            throw new BizException(403, "论文已锁定，不可编辑");
        }
        if (paper.getStatus() != PaperStatus.draft && paper.getStatus() != PaperStatus.returned) {
            throw new BizException(400, "论文状态不允许提交");
        }
        if (paper.getTeacherId() == null) {
            throw new BizException(400, "提交前必须选择指导或批阅教师");
        }

        Map<String, Object> canonicalSnapshot = snapshotAssembler.assembleForSnapshot(req.getPaperId());
        complianceValidator.validateSnapshot(canonicalSnapshot);
        String assembledJson = writeJson(canonicalSnapshot);

        SubmissionSnapshot latest = snapshotRepository.findByPaperIdAndCurrentTrue(req.getPaperId()).orElse(null);
        if (latest != null) {
            String latestJson = writeJson(parseJson(latest.getContentJson()));
            if (latestJson.equals(writeJson(parseJson(assembledJson)))) {
                throw new BizException(400, "当前内容与最新提交内容一致，不能重复提交");
            }
        }

        int nextVersion = latest == null ? 1 : latest.getVersion() + 1;
        if (latest != null) {
            latest.setCurrent(false);
            snapshotRepository.save(latest);
        }
        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setPaperId(req.getPaperId());
        snapshot.setVersion(nextVersion);
        snapshot.setContentJson(assembledJson);
        snapshot.setSnapshotType(SnapshotType.student_submit);
        snapshot.setOperatorId(login.getId());
        snapshot.setOperatorRole(OperatorRole.student);
        snapshot.setCurrent(true);
        try {
            snapshot = snapshotRepository.saveAndFlush(snapshot);
        } catch (DataIntegrityViolationException exception) {
            if (isSnapshotVersionConflict(exception)) {
                throw new BizException(409, "提交版本发生冲突，请刷新后重试");
            }
            throw exception;
        }

        PaperStatus previousStatus = paper.getStatus();
        PaperStatus nextStatus = PaperStatus.submitted;
        paper.setStatus(nextStatus);
        paper.setLocked(true);
        paper.setSubmittedAt(Instant.now());
        paper.setCurrentSnapshotId(snapshot.getId());
        paperRepository.save(paper);
        appendStatusLog(paper.getId(), nextStatus, previousStatus == PaperStatus.returned ? "学生重新提交论文" : "学生提交论文", login, previousStatus, nextStatus);

        return snapshot;
    }

    public List<Map<String, Object>> pendingReviews() {
        LoginUser login = LoginUser.require();
        if (login.getRole() != UserRole.teacher) {
            throw new BizException(403, "仅教师可查看待批阅列表");
        }
        return paperRepository.findByTeacherIdAndStatusOrderBySubmittedAtAsc(login.getId(), PaperStatus.submitted)
                .stream()
                .map(this::toPaperMap)
                .collect(Collectors.toList());
    }

    public Map<String, Object> snapshot(Long snapshotId) {
        SubmissionSnapshot snapshot = snapshotRepository.findById(snapshotId)
                .orElseThrow(() -> new BizException(404, "快照不存在"));
        Paper paper = paperRepository.findById(snapshot.getPaperId())
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (!isPaperVisible(paper, login)) {
            throw new BizException(403, "权限不足");
        }
        Map<String, Object> result = toSnapshotMap(snapshot);
        result.put("content", parseContent(snapshot.getContentJson()));
        return result;
    }

    public PaperDetailResponse detail(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (!isPaperVisible(paper, login)) {
            throw new BizException(403, "权限不足");
        }
        SubmissionSnapshot snapshot = snapshotRepository.findByPaperIdAndCurrentTrue(paperId)
                .orElse(null);
        List<Map<String, Object>> annotations = annotationRepository.findByPaperIdAndDeletedFalse(paperId)
                .stream().map(this::toAnnotationMap).collect(Collectors.toList());
        List<Map<String, Object>> reviews = reviewRecordRepository.findByPaperIdOrderByCreatedAtDesc(paperId)
                .stream().map(this::toReviewMap).collect(Collectors.toList());
        List<Map<String, Object>> statusLogs = statusLogRepository.findByPaperIdOrderByCreatedAtDesc(paperId)
                .stream().map(this::toStatusLogMap).collect(Collectors.toList());

        PaperDetailResponse result = new PaperDetailResponse();
        result.setPaper(toPaperMap(paper));
        result.setSnapshot(snapshot == null ? null : toSnapshotMap(snapshot));
        result.setContent(snapshot == null ? null : parseContent(snapshot.getContentJson()));
        result.setAnnotations(annotations);
        result.setReviews(reviews);
        result.setStatusLogs(statusLogs);
        result.setTimeline(timeline(paperId));
        return result;
    }

    @Transactional
    public ReviewRecord review(PaperReviewRequest req) {
        Paper paper = paperRepository.findByIdForUpdate(req.getPaperId())
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        requireAssignedTeacher(paper, login);
        if (paper.getStatus() != PaperStatus.submitted) {
            throw new BizException(400, "论文状态不允许批阅");
        }
        if (req.getAction() == null) {
            throw new BizException(400, "审批动作不能为空");
        }
        if (req.getAction() == ReviewAction.RETURN) {
            if (req.getReturnReason() == null || req.getReturnReason().isBlank()) {
                throw new BizException(400, "退回原因不能为空");
            }
        } else if (req.getAction() == ReviewAction.PASS) {
            if (req.getScore() == null && req.getGrade() == null) {
                throw new BizException(400, "评分和评审等级不能为空");
            }
            if (req.getScore() == null) {
                throw new BizException(400, "评分不能为空");
            }
            if (req.getGrade() == null) {
                throw new BizException(400, "评审等级不能为空");
            }
            if (req.getScore().compareTo(BigDecimal.ZERO) < 0 || req.getScore().compareTo(new BigDecimal("100")) > 0) {
                throw new BizException(400, "评分范围必须在0到100之间");
            }
        }
        SubmissionSnapshot snapshot = snapshotRepository.findByPaperIdAndCurrentTrue(req.getPaperId())
                .orElseThrow(() -> new BizException(404, "当前快照不存在"));
        ReviewRecord record = new ReviewRecord();
        record.setPaperId(paper.getId());
        record.setSnapshotId(snapshot.getId());
        record.setTeacherId(login.getId());
        record.setAction(req.getAction());
        record.setComment(req.getComment());
        record.setScore(req.getScore());
        record.setGrade(req.getGrade());
        record.setReturnReason(req.getReturnReason());
        PaperStatus previousStatus = paper.getStatus();
        record.setFromStatus(previousStatus);
        PaperStatus nextStatus = req.getAction() == ReviewAction.RETURN
                ? PaperStatus.returned
                : PaperStatus.completed;
        record.setToStatus(nextStatus);
        record.setSummary(buildReviewSummary(req));
        record = reviewRecordRepository.save(record);

        paper.setStatus(nextStatus);
        paper.setLocked(req.getAction() != ReviewAction.RETURN);
        paperRepository.save(paper);
        appendStatusLog(paper.getId(), nextStatus, buildReviewComment(req), login, previousStatus, nextStatus);
        return record;
    }

    public List<Map<String, Object>> timeline(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (!isPaperVisible(paper, login)) {
            throw new BizException(403, "权限不足");
        }
        List<SubmissionSnapshot> snapshots = snapshotRepository.findByPaperIdOrderByVersionDesc(paperId);
        List<Map<String, Object>> snapshotEvents = snapshots.stream().map(this::toSnapshotEvent).collect(Collectors.toList());
        List<Map<String, Object>> reviewEvents = reviewRecordRepository.findByPaperIdOrderByCreatedAtDesc(paperId)
                .stream().map(this::toReviewEvent).collect(Collectors.toList());
        List<Map<String, Object>> statusEvents = statusLogRepository.findByPaperIdOrderByCreatedAtDesc(paperId)
                .stream().map(this::toStatusLogEvent).collect(Collectors.toList());
        snapshotEvents.addAll(reviewEvents);
        snapshotEvents.addAll(statusEvents);
        snapshotEvents.sort((a, b) -> {
            String timeA = String.valueOf(a.get("time"));
            String timeB = String.valueOf(b.get("time"));
            return timeB.compareTo(timeA);
        });
        return snapshotEvents;
    }

    public List<Map<String, Object>> listAnnotations(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (!isPaperVisible(paper, login)) {
            throw new BizException(403, "权限不足");
        }
        return annotationRepository.findByPaperIdAndDeletedFalse(paperId)
                .stream().map(this::toAnnotationMap).collect(Collectors.toList());
    }

    @Transactional
    public Annotation addAnnotation(AnnotationCreateRequest req) {
        Paper paper = paperRepository.findByIdForUpdate(req.getPaperId())
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        requireAssignedTeacher(paper, login);
        if (paper.getStatus() != PaperStatus.submitted) {
            throw new BizException(400, "仅已提交论文可添加批注");
        }
        SubmissionSnapshot currentSnapshot = snapshotRepository.findByPaperIdAndCurrentTrue(req.getPaperId())
                .orElseThrow(() -> new BizException(404, "当前快照不存在"));
        if (req.getRangeStart() == null || req.getRangeEnd() == null) {
            throw new BizException(400, "批注区间不能为空");
        }
        if (req.getContent() == null || req.getContent().isBlank()) {
            throw new BizException(400, "批注内容不能为空");
        }
        SnapshotSelectionVerifier.VerifiedSelection verified = selectionVerifier.verify(
                currentSnapshot.getContentJson(), req.getChapterId(), req.getRangeStart(), req.getRangeEnd(),
                req.getSelectedText());
        Annotation annotation = new Annotation();
        annotation.setPaperId(req.getPaperId());
        annotation.setChapterId(req.getChapterId());
        annotation.setRangeStart(req.getRangeStart());
        annotation.setRangeEnd(req.getRangeEnd());
        annotation.setContent(req.getContent().trim());
        annotation.setCreatorId(login.getId());
        annotation.setSnapshotVersion(currentSnapshot.getVersion());
        annotation.setSelectedText(verified.selectedText());
        annotation.setAnchorJson(verified.anchorJson());
        annotation.setStatus(AnnotationStatus.unresolved);
        return annotationRepository.save(annotation);
    }

    @Transactional
    public Annotation updateAnnotation(Long id, AnnotationUpdateRequest req) {
        Annotation annotation = annotationRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "批注不存在"));
        LoginUser login = LoginUser.require();
        if (!login.getId().equals(annotation.getCreatorId())) {
            throw new BizException(403, "权限不足");
        }
        requireAnnotationEditable(annotation, login);
        if (req.getContent() == null || req.getContent().isBlank()) {
            throw new BizException(400, "批注内容不能为空");
        }
        annotation.setContent(req.getContent().trim());
        if (req.getStatus() != null) {
            annotation.setStatus(req.getStatus());
        }
        if (req.getReplyContent() != null) {
            annotation.setReplyContent(req.getReplyContent().isBlank() ? null : req.getReplyContent().trim());
        }
        return annotationRepository.save(annotation);
    }

    @Transactional
    public void deleteAnnotation(Long id) {
        Annotation annotation = annotationRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "批注不存在"));
        LoginUser login = LoginUser.require();
        if (!login.getId().equals(annotation.getCreatorId())) {
            throw new BizException(403, "权限不足");
        }
        requireAnnotationEditable(annotation, login);
        annotation.setDeleted(true);
        annotationRepository.save(annotation);
    }

    private boolean isPaperVisible(Paper paper, LoginUser user) {
        if (user.getRole() == UserRole.admin) {
            return true;
        }
        if (user.getRole() == UserRole.student) {
            return user.getId().equals(paper.getStudentId());
        }
        if (user.getRole() == UserRole.teacher) {
            return paper.getTeacherId() != null
                    && user.getId().equals(paper.getTeacherId())
                    && paper.getStatus() != PaperStatus.draft
                    && paper.getStatus() != PaperStatus.editing;
        }
        return false;
    }

    private void requireAssignedTeacher(Paper paper, LoginUser user) {
        if (user.getRole() != UserRole.teacher
                || paper.getTeacherId() == null
                || !user.getId().equals(paper.getTeacherId())) {
            throw new BizException(403, "非论文指定教师，无权操作");
        }
    }

    private void requireAnnotationEditable(Annotation annotation, LoginUser login) {
        Paper paper = paperRepository.findByIdForUpdate(annotation.getPaperId())
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        requireAssignedTeacher(paper, login);
        if (paper.getStatus() != PaperStatus.submitted) {
            throw new BizException(400, "批阅结束后批注不可修改");
        }
        SubmissionSnapshot currentSnapshot = snapshotRepository.findByPaperIdAndCurrentTrue(paper.getId())
                .orElseThrow(() -> new BizException(404, "当前快照不存在"));
        if (!Objects.equals(annotation.getSnapshotVersion(), currentSnapshot.getVersion())) {
            throw new BizException(400, "历史快照批注不可修改");
        }
    }

    private void appendStatusLog(Long paperId, PaperStatus status, String comment, LoginUser login, PaperStatus fromStatus, PaperStatus toStatus) {
        PaperStatusLog log = new PaperStatusLog();
        log.setPaperId(paperId);
        log.setStatus(status);
        log.setOperatorId(login.getId());
        log.setOperatorRole(login.getRole() == UserRole.teacher ? OperatorRole.teacher : OperatorRole.student);
        log.setComment(comment);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        statusLogRepository.save(log);
    }

    private String buildReviewComment(PaperReviewRequest req) {
        StringBuilder comment = new StringBuilder();
        if (req.getAction() == ReviewAction.RETURN) {
            comment.append("教师退回论文");
            if (req.getReturnReason() != null && !req.getReturnReason().isBlank()) {
                comment.append("：").append(req.getReturnReason());
            }
        } else {
            comment.append("教师通过论文");
            if (req.getScore() != null) {
                comment.append("，评分：").append(req.getScore());
            }
            if (req.getGrade() != null) {
                comment.append("，等级：").append(req.getGrade());
            }
        }
        return comment.toString();
    }

    private String buildReviewSummary(PaperReviewRequest req) {
        StringBuilder summary = new StringBuilder();
        if (req.getAction() == ReviewAction.RETURN) {
            summary.append("退回");
            if (req.getReturnReason() != null && !req.getReturnReason().isBlank()) {
                summary.append("：").append(req.getReturnReason());
            }
        } else {
            summary.append("通过");
            if (req.getScore() != null) {
                summary.append("，评分：").append(req.getScore());
            }
            if (req.getGrade() != null) {
                summary.append("，等级：").append(req.getGrade());
            }
        }
        return summary.toString();
    }

    private Map<String, Object> toPaperMap(Paper paper) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", paper.getId());
        map.put("title", paper.getTitle());
        map.put("courseName", paper.getCourseName());
        map.put("academicYear", paper.getAcademicYear());
        map.put("semester", paper.getSemester());
        map.put("studentId", paper.getStudentId());
        map.put("teacherId", paper.getTeacherId());
        map.put("templateVersionId", paper.getTemplateVersionId());
        map.put("status", paper.getStatus());
        map.put("locked", paper.getLocked());
        map.put("currentSnapshotId", paper.getCurrentSnapshotId());
        map.put("createdAt", paper.getCreatedAt());
        map.put("updatedAt", paper.getUpdatedAt());
        return map;
    }

    private PaperType paperTypeOf(Paper paper) {
        TemplateVersion version = templateVersionRepository.findById(paper.getTemplateVersionId())
                .orElseThrow(() -> new BizException(404, "论文模板版本不存在"));
        PaperTemplate template = templateRepository.findById(version.getTemplateId())
                .orElseThrow(() -> new BizException(404, "论文模板不存在"));
        return template.getPaperType();
    }

    private Map<String, Object> toSnapshotMap(SubmissionSnapshot snapshot) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", snapshot.getId());
        map.put("version", snapshot.getVersion());
        map.put("snapshotType", snapshot.getSnapshotType());
        map.put("operatorId", snapshot.getOperatorId());
        map.put("operatorRole", snapshot.getOperatorRole());
        map.put("submitTime", snapshot.getSubmitTime());
        map.put("current", snapshot.getCurrent());
        return map;
    }

    private Map<String, Object> parseContent(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return null;
        }
        return objectMapper.convertValue(parseJson(contentJson), Map.class);
    }

    private Map<String, Object> toAnnotationMap(Annotation annotation) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", annotation.getId());
        map.put("paperId", annotation.getPaperId());
        map.put("chapterId", annotation.getChapterId());
        map.put("rangeStart", annotation.getRangeStart());
        map.put("rangeEnd", annotation.getRangeEnd());
        map.put("content", annotation.getContent());
        map.put("creatorId", annotation.getCreatorId());
        map.put("snapshotVersion", annotation.getSnapshotVersion());
        map.put("selectedText", annotation.getSelectedText());
        map.put("anchorJson", annotation.getAnchorJson());
        map.put("status", annotation.getStatus());
        map.put("replyContent", annotation.getReplyContent());
        map.put("createdAt", annotation.getCreatedAt());
        map.put("updatedAt", annotation.getUpdatedAt());
        return map;
    }

    private Map<String, Object> toReviewMap(ReviewRecord review) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", review.getId());
        map.put("paperId", review.getPaperId());
        map.put("snapshotId", review.getSnapshotId());
        map.put("teacherId", review.getTeacherId());
        map.put("action", review.getAction());
        map.put("comment", review.getComment());
        map.put("score", review.getScore());
        map.put("grade", review.getGrade());
        map.put("returnReason", review.getReturnReason());
        map.put("fromStatus", review.getFromStatus());
        map.put("toStatus", review.getToStatus());
        map.put("summary", review.getSummary());
        map.put("createdAt", review.getCreatedAt());
        return map;
    }

    private Map<String, Object> toStatusLogMap(PaperStatusLog log) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", log.getId());
        map.put("paperId", log.getPaperId());
        map.put("status", log.getStatus());
        map.put("operatorId", log.getOperatorId());
        map.put("operatorRole", log.getOperatorRole());
        map.put("comment", log.getComment());
        map.put("fromStatus", log.getFromStatus());
        map.put("toStatus", log.getToStatus());
        map.put("createdAt", log.getCreatedAt());
        return map;
    }

    private Map<String, Object> toSnapshotEvent(SubmissionSnapshot snapshot) {
        Map<String, Object> map = new HashMap<>();
        map.put("eventType", "snapshot");
        map.put("paperId", snapshot.getPaperId());
        map.put("versionNo", snapshot.getVersion());
        map.put("time", snapshot.getSubmitTime().toString());
        map.put("operatorRole", snapshot.getOperatorRole());
        map.put("snapshotType", snapshot.getSnapshotType());
        return map;
    }

    private Map<String, Object> toReviewEvent(ReviewRecord review) {
        Map<String, Object> map = new HashMap<>();
        map.put("eventType", "review");
        map.put("paperId", review.getPaperId());
        map.put("action", review.getAction());
        map.put("versionNo", review.getSnapshotId());
        map.put("statusBefore", review.getFromStatus());
        map.put("statusAfter", review.getToStatus());
        map.put("reason", review.getReturnReason());
        map.put("comment", review.getComment());
        map.put("reviewerId", review.getTeacherId());
        map.put("summary", review.getSummary());
        map.put("time", review.getCreatedAt().toString());
        return map;
    }

    private Map<String, Object> toStatusLogEvent(PaperStatusLog log) {
        Map<String, Object> map = new HashMap<>();
        map.put("eventType", "status");
        map.put("paperId", log.getPaperId());
        map.put("status", log.getStatus());
        map.put("statusBefore", log.getFromStatus());
        map.put("statusAfter", log.getToStatus());
        map.put("reason", log.getComment());
        map.put("reviewerId", log.getOperatorId());
        map.put("time", log.getCreatedAt().toString());
        map.put("operatorRole", log.getOperatorRole());
        return map;
    }

    private JsonNode parseJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new BizException(400, "论文内容 JSON 格式非法");
        }
    }

    private String writeJson(Object content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException e) {
            throw new BizException(400, "论文内容序列化失败");
        }
    }

    private boolean isSnapshotVersionConflict(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException constraintViolation) {
                String constraintName = constraintViolation.getConstraintName();
                if (constraintName != null
                        && constraintName.toLowerCase().contains("uk_snapshot_version")) {
                    return true;
                }
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase().contains("uk_snapshot_version")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}

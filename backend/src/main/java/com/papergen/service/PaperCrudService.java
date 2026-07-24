package com.papergen.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.dto.PaperCreateRequest;
import com.papergen.dto.PaperUpdateRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PaperCrudService {
    private final PaperRepository paperRepository;
    private final PaperChapterRepository chapterRepository;
    private final PaperTemplateRepository templateRepository;
    private final TemplateVersionRepository versionRepository;
    private final SysUserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final PaperSnapshotAssembler snapshotAssembler;
    private final ResourceService resourceService;

    public PaperCrudService(PaperRepository paperRepository,
                            PaperChapterRepository chapterRepository,
                            PaperTemplateRepository templateRepository,
                            TemplateVersionRepository versionRepository,
                             SysUserRepository userRepository,
                             ObjectMapper objectMapper,
                             PaperSnapshotAssembler snapshotAssembler,
                             ResourceService resourceService) {
        this.paperRepository = paperRepository;
        this.chapterRepository = chapterRepository;
        this.templateRepository = templateRepository;
        this.versionRepository = versionRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.snapshotAssembler = snapshotAssembler;
        this.resourceService = resourceService;
    }

    @Transactional
    public Map<String, Object> create(PaperCreateRequest request) {
        LoginUser login = requireStudent();
        PaperTemplate template = templateRepository.findById(request.getTemplateId())
                .orElseThrow(() -> new BizException(404, "模板不存在"));
        if (template.getStatus() != EnableStatus.enabled) {
            throw new BizException(400, "模板未启用");
        }
        if (login.getCollegeId() == null || !login.getCollegeId().equals(template.getCollegeId())) {
            throw new BizException(403, "不能使用其他学院的模板");
        }
        Long teacherId = validateTeacher(request.getTeacherId(), login);
        TemplateVersion version = versionRepository
                .findByTemplateIdAndVersionNo(template.getId(), template.getCurrentVersion())
                .orElseThrow(() -> new BizException(404, "模板当前版本不存在"));

        Paper paper = new Paper();
        paper.setTitle(request.getTitle().trim());
        applyMetadata(paper, request.getTitleEn(), request.getMajorName(), request.getStudentNumber(),
                request.getGradeName(), request.getCourseName(), request.getAcademicYear(), request.getSemester(),
                request.getWorkType(), request.getCompletionYear(), request.getCompletionMonth());
        paper.setStudentId(login.getId());
        paper.setTeacherId(teacherId);
        paper.setTemplateVersionId(version.getId());
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper = paperRepository.save(paper);
        createChapters(paper.getId(), version.getStructureJson());
        return PaperSnapshotAssembler.paperMap(paper, template, version);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        LoginUser login = LoginUser.require();
        List<Paper> papers;
        if (login.getRole() == UserRole.student) {
            papers = paperRepository.findByStudentIdOrderByUpdatedAtDesc(login.getId());
        } else if (login.getRole() == UserRole.teacher) {
            papers = paperRepository.findByTeacherIdAndStatusOrderBySubmittedAtAsc(
                    login.getId(), PaperStatus.submitted);
        } else {
            papers = paperRepository.findAllByOrderByUpdatedAtDesc();
        }
        return papers.stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listTeachers() {
        LoginUser login = requireStudent();
        if (login.getCollegeId() == null) return List.of();
        return userRepository.findByRoleAndStatusAndCollegeIdOrderByNameAsc(
                        UserRole.teacher, EnableStatus.enabled, login.getCollegeId()).stream()
                .map(teacher -> Map.<String, Object>of("id", teacher.getId(), "name", teacher.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(Long paperId) {
        Paper paper = requireVisible(paperId);
        return snapshotAssembler.assemble(paper.getId());
    }

    @Transactional
    public Map<String, Object> update(Long paperId, PaperUpdateRequest request) {
        Paper paper = requireOwnedEditable(paperId);
        if (!Objects.equals(paper.getLockVersion(), request.getLockVersion())) {
            throw new BizException(409, "论文已被其他请求修改，请刷新后重试");
        }
        paper.setTitle(request.getTitle().trim());
        applyUpdateMetadata(paper, request.getTitleEn(), request.getMajorName(), request.getStudentNumber(),
                request.getGradeName(), request.getCourseName(), request.getAcademicYear(), request.getSemester(),
                request.getWorkType(), request.getCompletionYear(), request.getCompletionMonth());
        if (request.getTeacherId() != null) {
            paper.setTeacherId(validateTeacher(request.getTeacherId(), LoginUser.require()));
        }
        paper = paperRepository.saveAndFlush(paper);
        return summary(paper);
    }

    @Transactional
    public void delete(Long paperId) {
        Paper paper = requireOwnedEditable(paperId);
        resourceService.preparePaperDeletion(paperId);
        paperRepository.delete(paper);
    }

    public Paper requireVisible(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        boolean visible = login.getRole() == UserRole.admin
                || (login.getRole() == UserRole.student && login.getId().equals(paper.getStudentId()))
                || (login.getRole() == UserRole.teacher
                    && login.getId().equals(paper.getTeacherId())
                    && (paper.getStatus() == PaperStatus.submitted
                        || paper.getStatus() == PaperStatus.completed));
        if (!visible) {
            throw new BizException(403, "无权访问该论文");
        }
        return paper;
    }

    public Paper requireOwnedEditable(Long paperId) {
        Paper paper = paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = requireStudent();
        if (!login.getId().equals(paper.getStudentId())) {
            throw new BizException(403, "无权修改该论文");
        }
        if ((paper.getStatus() != PaperStatus.draft && paper.getStatus() != PaperStatus.returned)
                || Boolean.TRUE.equals(paper.getLocked())) {
            throw new BizException(403, "论文当前为只读状态");
        }
        return paper;
    }

    private void createChapters(Long paperId, String structureJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(structureJson);
        } catch (JsonProcessingException e) {
            throw new BizException(422, "模板章节结构损坏");
        }
        JsonNode nodes = root.isArray() ? root : firstArray(root, "chapters", "sections", "structure");
        if (nodes == null || !nodes.isArray() || nodes.isEmpty()) {
            throw new BizException(422, "模板没有可用章节");
        }
        int[] order = {0};
        createChapterLevel(paperId, null, 1, nodes, order);
    }

    private void createChapterLevel(Long paperId, Long parentId, int level, JsonNode nodes, int[] order) {
        for (JsonNode node : nodes) {
            String title = node.path("title").asText("").trim();
            if (title.isEmpty()) {
                continue;
            }
            PaperChapter chapter = new PaperChapter();
            chapter.setPaperId(paperId);
            chapter.setParentId(parentId);
            chapter.setLevelNo(level);
            chapter.setSortOrder(order[0]++);
            chapter.setTitle(title);
            chapter.setSectionKey(trimToNull(node.path("key").asText(null)));
            chapter.setContent("");
            chapter.setRequiredFlag(node.path("required").asBoolean(false));
            chapter.setEditableFlag(node.path("editable").asBoolean(true));
            chapter = chapterRepository.save(chapter);
            JsonNode children = node.get("children");
            if (children != null && children.isArray()) {
                createChapterLevel(paperId, chapter.getId(), level + 1, children, order);
            }
        }
    }

    private Long validateTeacher(Long requestedTeacherId, LoginUser login) {
        if (requestedTeacherId == null) {
            return null;
        }
        SysUser teacher = userRepository.findById(requestedTeacherId)
                .orElseThrow(() -> new BizException(400, "所选教师不存在"));
        if (teacher.getRole() != UserRole.teacher || teacher.getStatus() != EnableStatus.enabled
                || !Objects.equals(teacher.getCollegeId(), login.getCollegeId())) {
            throw new BizException(400, "所选教师不可用");
        }
        return teacher.getId();
    }

    private Map<String, Object> summary(Paper paper) {
        TemplateVersion version = versionRepository.findById(paper.getTemplateVersionId())
                .orElseThrow(() -> new BizException(500, "论文模板版本不存在"));
        PaperTemplate template = templateRepository.findById(version.getTemplateId())
                .orElseThrow(() -> new BizException(500, "论文模板不存在"));
        return PaperSnapshotAssembler.paperMap(paper, template, version);
    }

    private static LoginUser requireStudent() {
        LoginUser login = LoginUser.require();
        if (login.getRole() != UserRole.student) {
            throw new BizException(403, "仅学生可以执行此操作");
        }
        return login;
    }

    private static JsonNode firstArray(JsonNode root, String... names) {
        for (String name : names) {
            JsonNode node = root.get(name);
            if (node != null && node.isArray()) return node;
        }
        return null;
    }

    private static void applyMetadata(Paper paper,
                                      String titleEn,
                                      String majorName,
                                      String studentNumber,
                                      String gradeName,
                                      String courseName,
                                      String academicYear,
                                      String semester,
                                      String workType,
                                      Integer completionYear,
                                      Integer completionMonth) {
        paper.setTitleEn(trimToNull(titleEn));
        paper.setMajorName(trimToNull(majorName));
        paper.setStudentNumber(trimToNull(studentNumber));
        paper.setGradeName(trimToNull(gradeName));
        paper.setCourseName(trimToNull(courseName));
        paper.setAcademicYear(trimToNull(academicYear));
        paper.setSemester(trimToNull(semester));
        if (workType != null) {
            String normalized = workType.trim().toUpperCase();
            if (!List.of("THESIS", "DESIGN").contains(normalized)) {
                throw new BizException(400, "论文类型必须为 THESIS 或 DESIGN");
            }
            paper.setWorkType(normalized);
        }
        if (completionYear != null && (completionYear < 2000 || completionYear > 9999)) {
            throw new BizException(400, "完成年份无效");
        }
        if (completionMonth != null && (completionMonth < 1 || completionMonth > 12)) {
            throw new BizException(400, "完成月份无效");
        }
        paper.setCompletionYear(completionYear);
        paper.setCompletionMonth(completionMonth);
    }

    private static void applyUpdateMetadata(Paper paper,
                                            String titleEn,
                                            String majorName,
                                            String studentNumber,
                                            String gradeName,
                                            String courseName,
                                            String academicYear,
                                            String semester,
                                            String workType,
                                            Integer completionYear,
                                            Integer completionMonth) {
        if (titleEn != null) paper.setTitleEn(trimToNull(titleEn));
        if (majorName != null) paper.setMajorName(trimToNull(majorName));
        if (studentNumber != null) paper.setStudentNumber(trimToNull(studentNumber));
        if (gradeName != null) paper.setGradeName(trimToNull(gradeName));
        if (courseName != null) paper.setCourseName(trimToNull(courseName));
        if (academicYear != null) paper.setAcademicYear(trimToNull(academicYear));
        if (semester != null) paper.setSemester(trimToNull(semester));
        if (workType != null || completionYear != null || completionMonth != null) {
            applyMetadata(paper, paper.getTitleEn(), paper.getMajorName(), paper.getStudentNumber(),
                    paper.getGradeName(), paper.getCourseName(), paper.getAcademicYear(), paper.getSemester(),
                    workType == null ? paper.getWorkType() : workType,
                    completionYear == null ? paper.getCompletionYear() : completionYear,
                    completionMonth == null ? paper.getCompletionMonth() : completionMonth);
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

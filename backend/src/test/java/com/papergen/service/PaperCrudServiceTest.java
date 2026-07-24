package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.PaperCreateRequest;
import com.papergen.dto.PaperUpdateRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaperCrudServiceTest {
    private PaperRepository papers;
    private PaperChapterRepository chapters;
    private PaperTemplateRepository templates;
    private TemplateVersionRepository versions;
    private SysUserRepository users;
    private PaperSnapshotAssembler assembler;
    private ResourceService resources;
    private PaperCrudService service;

    @BeforeEach
    void setUp() {
        papers = mock(PaperRepository.class);
        chapters = mock(PaperChapterRepository.class);
        templates = mock(PaperTemplateRepository.class);
        versions = mock(TemplateVersionRepository.class);
        users = mock(SysUserRepository.class);
        assembler = mock(PaperSnapshotAssembler.class);
        resources = mock(ResourceService.class);
        service = new PaperCrudService(papers, chapters, templates, versions, users,
                new ObjectMapper(), assembler, resources);
        authenticate(10L, 1L, UserRole.student);
    }

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsPaperFromCurrentEnabledTemplateVersionAndFreezesChapters() {
        PaperTemplate template = template(PaperType.project);
        TemplateVersion version = version("[{\"key\":\"abstract_zh\",\"title\":\"摘要\",\"required\":true},"
                + "{\"key\":\"body\",\"title\":\"正文\",\"children\":[{\"key\":\"chapter_1\",\"title\":\"引言\"}]}]");
        when(templates.findById(3L)).thenReturn(Optional.of(template));
        when(versions.findByTemplateIdAndVersionNo(3L, "2.0.0")).thenReturn(Optional.of(version));
        when(papers.save(any())).thenAnswer(invocation -> {
            Paper paper = invocation.getArgument(0);
            paper.setId(20L);
            paper.setLockVersion(0);
            return paper;
        });
        when(chapters.save(any())).thenAnswer(invocation -> {
            var chapter = invocation.getArgument(0, com.papergen.entity.PaperChapter.class);
            chapter.setId((long) chapter.getSortOrder() + 100);
            return chapter;
        });

        PaperCreateRequest request = new PaperCreateRequest();
        request.setTitle("项目论文");
        request.setTemplateId(3L);
        service.create(request);

        var captor = org.mockito.ArgumentCaptor.forClass(com.papergen.entity.PaperChapter.class);
        verify(chapters, org.mockito.Mockito.times(3)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(com.papergen.entity.PaperChapter::getTitle)
                .containsExactly("摘要", "正文", "引言");
        assertThat(captor.getAllValues()).extracting(com.papergen.entity.PaperChapter::getSectionKey)
                .containsExactly("abstract_zh", "body", "chapter_1");
        assertThat(captor.getAllValues().get(2).getParentId()).isEqualTo(101L);
    }

    @Test
    void coursePaperCanBeCreatedWithoutTeacher() {
        PaperTemplate template = template(PaperType.course);
        TemplateVersion version = version("[{\"title\":\"正文\"}]");
        when(templates.findById(3L)).thenReturn(Optional.of(template));
        when(versions.findByTemplateIdAndVersionNo(3L, "2.0.0")).thenReturn(Optional.of(version));
        when(papers.save(any())).thenAnswer(invocation -> {
            Paper paper = invocation.getArgument(0);
            paper.setId(20L);
            paper.setLockVersion(0);
            return paper;
        });
        when(chapters.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PaperCreateRequest request = new PaperCreateRequest();
        request.setTitle("课程论文");
        request.setTemplateId(3L);

        service.create(request);

        var captor = org.mockito.ArgumentCaptor.forClass(Paper.class);
        verify(papers).save(captor.capture());
        assertThat(captor.getValue().getTeacherId()).isNull();
    }

    @Test
    void projectPaperCanAssignTeacherAtCreation() {
        PaperTemplate template = template(PaperType.project);
        TemplateVersion version = version("[{\"title\":\"正文\"}]");
        when(templates.findById(3L)).thenReturn(Optional.of(template));
        when(versions.findByTemplateIdAndVersionNo(3L, "2.0.0")).thenReturn(Optional.of(version));
        when(users.findById(88L)).thenReturn(Optional.of(enabledTeacher(88L, 1L)));
        when(papers.save(any())).thenAnswer(invocation -> {
            Paper paper = invocation.getArgument(0);
            paper.setId(20L);
            paper.setLockVersion(0);
            return paper;
        });
        when(chapters.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PaperCreateRequest request = new PaperCreateRequest();
        request.setTitle("项目论文");
        request.setTemplateId(3L);
        request.setTeacherId(88L);

        service.create(request);

        var captor = org.mockito.ArgumentCaptor.forClass(Paper.class);
        verify(papers).save(captor.capture());
        assertThat(captor.getValue().getTeacherId()).isEqualTo(88L);
    }

    @Test
    void updateCanAssignTeacherBeforeSubmission() throws Exception {
        Paper paper = new Paper();
        paper.setId(5L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setLockVersion(0);
        paper.setTemplateVersionId(7L);
        when(papers.findByIdForUpdate(5L)).thenReturn(Optional.of(paper));
        when(users.findById(88L)).thenReturn(Optional.of(enabledTeacher(88L, 1L)));
        when(papers.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versions.findById(7L)).thenReturn(Optional.of(version("[{\"title\":\"正文\"}]")));
        when(templates.findById(3L)).thenReturn(Optional.of(template(PaperType.graduation)));
        PaperUpdateRequest request = new ObjectMapper().readValue(
                "{\"title\":\"毕业论文\",\"lockVersion\":0,\"teacherId\":88}",
                PaperUpdateRequest.class);

        service.update(5L, request);

        assertThat(paper.getTeacherId()).isEqualTo(88L);
    }

    @Test
    void updatePersistsFormalCoverMetadata() throws Exception {
        Paper paper = new Paper();
        paper.setId(5L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setLockVersion(0);
        paper.setTemplateVersionId(7L);
        when(papers.findByIdForUpdate(5L)).thenReturn(Optional.of(paper));
        when(papers.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versions.findById(7L)).thenReturn(Optional.of(version("[{\"title\":\"正文\"}]")));
        when(templates.findById(3L)).thenReturn(Optional.of(template(PaperType.graduation)));
        PaperUpdateRequest request = new ObjectMapper().readValue("""
                {"title":"毕业论文","lockVersion":0,"titleEn":"Formal Thesis","majorName":"计算机科学",
                 "studentNumber":"42310001","gradeName":"2023级","workType":"DESIGN",
                 "completionYear":2026,"completionMonth":7}
                """, PaperUpdateRequest.class);

        service.update(5L, request);

        assertThat(paper.getTitleEn()).isEqualTo("Formal Thesis");
        assertThat(paper.getMajorName()).isEqualTo("计算机科学");
        assertThat(paper.getStudentNumber()).isEqualTo("42310001");
        assertThat(paper.getWorkType()).isEqualTo("DESIGN");
        assertThat(paper.getCompletionYear()).isEqualTo(2026);
        assertThat(paper.getCompletionMonth()).isEqualTo(7);
    }

    @Test
    void titleUpdateRejectsStaleLockVersion() {
        Paper paper = new Paper();
        paper.setId(5L);
        paper.setStudentId(10L);
        paper.setLockVersion(4);
        when(papers.findByIdForUpdate(5L)).thenReturn(Optional.of(paper));
        PaperUpdateRequest request = new PaperUpdateRequest();
        request.setTitle("新题目");
        request.setLockVersion(3);

        assertThatThrownBy(() -> service.update(5L, request))
                .isInstanceOfSatisfying(BizException.class, e -> assertThat(e.getCode()).isEqualTo(409));
    }

    @Test
    void listsOnlySafeTeacherFieldsForStudentsCollege() {
        SysUser teacher = new SysUser();
        teacher.setId(88L);
        teacher.setName("王老师");
        teacher.setUsername("private-login");
        teacher.setPasswordHash("never-expose");
        teacher.setRole(UserRole.teacher);
        teacher.setStatus(EnableStatus.enabled);
        teacher.setCollegeId(1L);
        when(users.findByRoleAndStatusAndCollegeIdOrderByNameAsc(
                UserRole.teacher, EnableStatus.enabled, 1L)).thenReturn(List.of(teacher));

        var result = service.listTeachers();

        assertThat(result).containsExactly(java.util.Map.of("id", 88L, "name", "王老师"));
        assertThat(result.get(0)).doesNotContainKeys("username", "passwordHash", "role");
    }

    @Test
    void assignedTeacherCannotReadLiveDraftBeforeSubmission() {
        Paper draft = new Paper();
        draft.setId(5L);
        draft.setStudentId(10L);
        draft.setTeacherId(88L);
        draft.setStatus(PaperStatus.draft);
        when(papers.findById(5L)).thenReturn(Optional.of(draft));
        authenticate(88L, 1L, UserRole.teacher);

        assertThatThrownBy(() -> service.detail(5L))
                .isInstanceOfSatisfying(BizException.class, e -> assertThat(e.getCode()).isEqualTo(403));
    }

    @Test
    void deletingPaperSchedulesItsStoredFilesForCleanup() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));

        service.delete(1L);

        verify(resources).preparePaperDeletion(1L);
        verify(papers).delete(paper);
    }

    @Test
    void courseMetadataFlowsFromCreateRequestIntoThePersistedPaper() throws Exception {
        PaperTemplate template = template(PaperType.course);
        TemplateVersion version = version("[{\"title\":\"Body\"}]");
        when(templates.findById(3L)).thenReturn(Optional.of(template));
        when(versions.findByTemplateIdAndVersionNo(3L, "2.0.0")).thenReturn(Optional.of(version));
        when(papers.save(any())).thenAnswer(invocation -> {
            Paper paper = invocation.getArgument(0);
            paper.setId(20L);
            paper.setLockVersion(0);
            return paper;
        });
        when(chapters.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PaperCreateRequest request = new ObjectMapper().readValue("""
                {"title":"Course paper","templateId":3,"courseName":"Machine Learning",
                "academicYear":"2025-2026","semester":"Spring"}
                """, PaperCreateRequest.class);

        service.create(request);

        var captor = org.mockito.ArgumentCaptor.forClass(Paper.class);
        verify(papers).save(captor.capture());
        assertThat(new ObjectMapper().convertValue(captor.getValue(), java.util.Map.class))
                .containsEntry("courseName", "Machine Learning")
                .containsEntry("academicYear", "2025-2026")
                .containsEntry("semester", "Spring");
    }

    private PaperTemplate template(PaperType type) {
        PaperTemplate template = new PaperTemplate();
        template.setId(3L);
        template.setCollegeId(1L);
        template.setStatus(EnableStatus.enabled);
        template.setCurrentVersion("2.0.0");
        template.setPaperType(type);
        return template;
    }

    private TemplateVersion version(String structure) {
        TemplateVersion version = new TemplateVersion();
        version.setId(7L);
        version.setTemplateId(3L);
        version.setVersionNo("2.0.0");
        version.setStructureJson(structure);
        version.setFormatJson("{}");
        return version;
    }

    private SysUser enabledTeacher(Long id, Long collegeId) {
        SysUser teacher = new SysUser();
        teacher.setId(id);
        teacher.setRole(UserRole.teacher);
        teacher.setStatus(EnableStatus.enabled);
        teacher.setCollegeId(collegeId);
        return teacher;
    }

    private static void authenticate(long id, long collegeId, UserRole role) {
        LoginUser user = new LoginUser();
        user.setId(id);
        user.setCollegeId(collegeId);
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }
}

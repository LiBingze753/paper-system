package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.DocxPaperRenderer;
import com.papergen.document.CoursePaperComplianceValidator;
import com.papergen.document.PaperDocumentAssembler;
import com.papergen.document.PaperDocumentModel;
import com.papergen.document.RichDocumentCodec;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.entity.Paper;
import com.papergen.repository.PaperRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocxExportServiceTest {
    private PaperRepository paperRepository;
    private PaperDocumentAssembler assembler;
    private DocxPaperRenderer renderer;
    private DocxExportService service;
    private PaperDocumentModel model;

    @BeforeEach
    void setUp() throws Exception {
        paperRepository = mock(PaperRepository.class);
        assembler = mock(PaperDocumentAssembler.class);
        renderer = mock(DocxPaperRenderer.class);
        service = new DocxExportService(paperRepository, assembler, renderer,
                new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper())));
        ObjectMapper mapper = new ObjectMapper();
        model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "课程论文", PaperType.course, PaperStatus.draft,
                        "学生", "学院", "教师"),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "1", mapper.readTree("[]")),
                new TemplateFormatCodec(mapper).defaults(), List.of(), List.of(), List.of(), Map.of());
        authenticate(10L, UserRole.student);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void readablePaperUsesUnifiedDocumentModelAndRenderer() {
        Paper paper = paper(1L, 10L, 20L, "课程/论文");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(assembler.assemble(1L)).thenReturn(model);
        when(renderer.render(model)).thenReturn(new byte[]{1, 2, 3});

        DocxExport exported = service.export(1L);

        assertEquals("课程_论文.docx", exported.filename());
        assertArrayEquals(new byte[]{1, 2, 3}, exported.bytes());
        verify(assembler).assemble(1L);
        verify(renderer).render(model);
    }

    @Test
    void assignedTeacherMayExportSubmittedPaperButUnassignedTeacherIsDenied() {
        Paper paper = paper(1L, 10L, 20L, "Course paper");
        paper.setStatus(PaperStatus.submitted);
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(assembler.assemble(1L)).thenReturn(model);
        when(renderer.render(model)).thenReturn(new byte[]{1});

        authenticate(20L, UserRole.teacher);
        assertEquals(1, service.export(1L).bytes().length);

        authenticate(21L, UserRole.teacher);
        BizException error = assertThrows(BizException.class, () -> service.export(1L));
        assertEquals(403, error.getCode());
    }

    @Test
    void rejectsIncompleteFormalCourseBeforeDocxRendererIsInvoked() throws Exception {
        Paper paper = paper(1L, 10L, 20L, "课程论文");
        ObjectMapper mapper = new ObjectMapper();
        PaperDocumentModel incompleteFormalCourse = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        1L, "课程论文", PaperType.course, PaperStatus.draft,
                        "张同学", "计算机与人工智能学院", "",
                        "", "", "", "", "COURSE_REPORT", null, null, "", "", ""),
                new PaperDocumentModel.TemplateInfo(
                        3L, 7L, CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION,
                        mapper.readTree("[]")),
                new TemplateFormatCodec(mapper).defaults(),
                List.of(), List.of(), List.of(), Map.of());
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(assembler.assemble(1L)).thenReturn(incompleteFormalCourse);

        BizException error = assertThrows(BizException.class, () -> service.export(1L));

        assertEquals(422, error.getCode());
        verify(renderer, never()).render(incompleteFormalCourse);
    }

    private void authenticate(Long id, UserRole role) {
        LoginUser user = new LoginUser();
        user.setId(id);
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    private Paper paper(Long id, Long studentId, Long teacherId, String title) {
        Paper paper = new Paper();
        paper.setId(id);
        paper.setStudentId(studentId);
        paper.setTeacherId(teacherId);
        paper.setTitle(title);
        paper.setStatus(PaperStatus.draft);
        return paper;
    }
}

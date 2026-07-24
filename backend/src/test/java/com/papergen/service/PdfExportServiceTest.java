package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.PaperDocumentAssembler;
import com.papergen.document.PaperDocumentModel;
import com.papergen.document.PdfPaperRenderer;
import com.papergen.document.CoursePaperComplianceValidator;
import com.papergen.document.RichDocumentCodec;
import com.papergen.document.TemplateFormatCodec;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.entity.Paper;
import com.papergen.repository.PaperRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PdfExportServiceTest {
    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assignedTeacherMayExportSubmittedPaperAndOtherTeacherIsDenied() throws Exception {
        PaperRepository papers = mock(PaperRepository.class);
        PaperDocumentAssembler assembler = mock(PaperDocumentAssembler.class);
        PdfPaperRenderer renderer = mock(PdfPaperRenderer.class);
        PdfExportService service = new PdfExportService(papers, assembler, renderer,
                new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper())));
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(20L);
        paper.setTitle("Paper");
        paper.setStatus(PaperStatus.submitted);
        ObjectMapper mapper = new ObjectMapper();
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "Paper", PaperType.course, PaperStatus.submitted,
                        "student", "college", "teacher"),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "legacy", mapper.readTree("[]")),
                new TemplateFormatCodec(mapper).defaults(), List.of(), List.of(), List.of(), Map.of());
        when(papers.findById(1L)).thenReturn(Optional.of(paper));
        when(assembler.assemble(1L)).thenReturn(model);
        when(renderer.render(model)).thenReturn(new byte[]{1});

        authenticate(20L, UserRole.teacher);
        assertEquals("Paper.pdf", service.export(1L).filename());

        authenticate(21L, UserRole.teacher);
        BizException error = assertThrows(BizException.class, () -> service.export(1L));
        assertEquals(403, error.getCode());
    }

    @Test
    void rejectsIncompleteFormalCourseBeforePdfRendererIsInvoked() throws Exception {
        PaperRepository papers = mock(PaperRepository.class);
        PaperDocumentAssembler assembler = mock(PaperDocumentAssembler.class);
        PdfPaperRenderer renderer = mock(PdfPaperRenderer.class);
        PdfExportService service = new PdfExportService(papers, assembler, renderer,
                new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper())));
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(20L);
        paper.setTitle("课程论文");
        paper.setStatus(PaperStatus.draft);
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
        when(papers.findById(1L)).thenReturn(Optional.of(paper));
        when(assembler.assemble(1L)).thenReturn(incompleteFormalCourse);
        authenticate(10L, UserRole.student);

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
}

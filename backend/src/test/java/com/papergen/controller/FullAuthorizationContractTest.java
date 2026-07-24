package com.papergen.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.dto.PaperCreateRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.SysUser;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import com.papergen.service.PaperCrudService;
import com.papergen.service.PaperSnapshotAssembler;
import com.papergen.service.ResourceService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FullAuthorizationContractTest {
    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anotherStudentCannotReadPaperByGuessingItsId() {
        PaperRepository papers = mock(PaperRepository.class);
        PaperCrudService service = service(papers, mock(PaperTemplateRepository.class), mock(SysUserRepository.class));
        Paper paper = new Paper();
        paper.setId(5L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        when(papers.findById(5L)).thenReturn(Optional.of(paper));
        authenticate(11L, 1L, UserRole.student);

        BizException error = assertThrows(BizException.class, () -> service.detail(5L));

        assertEquals(403, error.getCode());
    }

    @Test
    void coursePaperRejectsTeacherFromAnotherCollege() {
        PaperRepository papers = mock(PaperRepository.class);
        PaperTemplateRepository templates = mock(PaperTemplateRepository.class);
        SysUserRepository users = mock(SysUserRepository.class);
        PaperCrudService service = service(papers, templates, users);
        PaperTemplate template = new PaperTemplate();
        template.setId(3L);
        template.setCollegeId(1L);
        template.setStatus(EnableStatus.enabled);
        template.setPaperType(PaperType.course);
        SysUser teacher = new SysUser();
        teacher.setId(88L);
        teacher.setCollegeId(2L);
        teacher.setRole(UserRole.teacher);
        teacher.setStatus(EnableStatus.enabled);
        when(templates.findById(3L)).thenReturn(Optional.of(template));
        when(users.findById(88L)).thenReturn(Optional.of(teacher));
        authenticate(10L, 1L, UserRole.student);
        PaperCreateRequest request = new PaperCreateRequest();
        request.setTitle("课程论文");
        request.setTemplateId(3L);
        request.setTeacherId(88L);

        BizException error = assertThrows(BizException.class, () -> service.create(request));

        assertEquals(400, error.getCode());
    }

    private PaperCrudService service(PaperRepository papers, PaperTemplateRepository templates,
                                     SysUserRepository users) {
        return new PaperCrudService(papers, mock(PaperChapterRepository.class), templates,
                mock(TemplateVersionRepository.class), users, new ObjectMapper(),
                mock(PaperSnapshotAssembler.class), mock(ResourceService.class));
    }

    private void authenticate(Long id, Long collegeId, UserRole role) {
        LoginUser user = new LoginUser();
        user.setId(id);
        user.setCollegeId(collegeId);
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }
}

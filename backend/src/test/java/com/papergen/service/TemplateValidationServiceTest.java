package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.TemplateStructureCodec;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.dto.TemplateSaveRequest;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TemplateValidationServiceTest {
    private ObjectMapper objectMapper;
    private PaperTemplateRepository templates;
    private TemplateVersionRepository versions;
    private TemplateService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        templates = mock(PaperTemplateRepository.class);
        versions = mock(TemplateVersionRepository.class);
        CollegeService colleges = mock(CollegeService.class);
        service = new TemplateService(templates, versions, colleges, objectMapper,
                new TemplateStructureCodec(objectMapper), new TemplateFormatCodec(objectMapper));
        LoginUser user = new LoginUser();
        user.setId(1L);
        user.setRole(UserRole.admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createStoresCanonicalValidatedStructureAndFormat() throws Exception {
        when(templates.save(any())).thenAnswer(invocation -> {
            PaperTemplate template = invocation.getArgument(0);
            template.setId(5L);
            template.prePersist();
            return template;
        });
        when(versions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        TemplateSaveRequest request = new TemplateSaveRequest();
        request.setName("课程论文模板");
        request.setCollegeId(2L);
        request.setPaperType(PaperType.course);
        request.setStatus(EnableStatus.enabled);
        request.setStructure(objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面","editable":false},
                  {"key":"abstract_zh","title":"摘要"},
                  {"key":"keywords_zh","title":"关键词"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"}
                ]
                """));
        request.setFormat(objectMapper.readTree("{}"));

        service.create(request);

        ArgumentCaptor<TemplateVersion> captor = ArgumentCaptor.forClass(TemplateVersion.class);
        verify(versions).save(captor.capture());
        assertThat(captor.getValue().getStructureJson()).contains("\"editable\":false", "\"maxLevel\":3");
        assertThat(captor.getValue().getFormatJson()).contains("\"page\"", "\"fontFamilyEn\"");
    }

    @Test
    void listAppliesCollegeTypeAndStatusFiltersForAdmins() {
        PaperTemplate first = template(1L, 1L, PaperType.course, EnableStatus.enabled);
        PaperTemplate second = template(2L, 2L, PaperType.course, EnableStatus.enabled);
        PaperTemplate third = template(3L, 1L, PaperType.graduation, EnableStatus.disabled);
        when(templates.findAll()).thenReturn(List.of(first, second, third));

        assertThat(service.list(1L, PaperType.course, EnableStatus.enabled)).containsExactly(first);
    }

    @Test
    void formalCourseTemplateCannotPublishAnUnrecognizedVersion() throws Exception {
        PaperTemplate template = template(9L, 2L, PaperType.course, EnableStatus.enabled);
        template.setCurrentVersion("swufe-course-2026.1");
        when(templates.findById(9L)).thenReturn(java.util.Optional.of(template));
        TemplateSaveRequest request = new TemplateSaveRequest();
        request.setName("西南财经大学课程论文模板");
        request.setCollegeId(2L);
        request.setPaperType(PaperType.course);
        request.setStatus(EnableStatus.enabled);
        request.setStructure(objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面","editable":false},
                  {"key":"abstract_zh","title":"摘要"},
                  {"key":"keywords_zh","title":"关键词"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"}
                ]
                """));
        request.setFormat(objectMapper.readTree("{}"));

        assertThatThrownBy(() -> service.publishNewVersion(9L, request))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("正式课程论文模板");

        verify(templates, never()).save(any());
        verify(versions, never()).save(any());
    }

    private static PaperTemplate template(Long id, Long collegeId, PaperType type, EnableStatus status) {
        PaperTemplate template = new PaperTemplate();
        template.setId(id);
        template.setCollegeId(collegeId);
        template.setPaperType(type);
        template.setStatus(status);
        return template;
    }
}

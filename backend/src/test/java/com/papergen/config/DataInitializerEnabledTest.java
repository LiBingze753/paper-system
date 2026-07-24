package com.papergen.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.TemplateStructureCodec;
import com.papergen.entity.College;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataInitializerEnabledTest {
    @Test
    void demoDataShouldCreateAllThreePaperTypeTemplates() {
        SysUserRepository users = mock(SysUserRepository.class);
        CollegeRepository colleges = mock(CollegeRepository.class);
        PaperTemplateRepository templates = mock(PaperTemplateRepository.class);
        TemplateVersionRepository versions = mock(TemplateVersionRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AtomicLong collegeIds = new AtomicLong(1);
        AtomicLong templateIds = new AtomicLong(1);
        when(users.count()).thenReturn(0L);
        when(encoder.encode(any())).thenReturn("hash");
        when(colleges.save(any())).thenAnswer(invocation -> {
            College college = invocation.getArgument(0);
            college.setId(collegeIds.getAndIncrement());
            return college;
        });
        when(templates.save(any())).thenAnswer(invocation -> {
            PaperTemplate template = invocation.getArgument(0);
            template.setId(templateIds.getAndIncrement());
            return template;
        });

        new DataInitializer(users, colleges, templates, versions, encoder).run();

        var templateCaptor = org.mockito.ArgumentCaptor.forClass(PaperTemplate.class);
        verify(templates, times(3)).save(templateCaptor.capture());
        assertThat(templateCaptor.getAllValues()).anySatisfy(template -> {
            assertThat(template.getPaperType()).isEqualTo(com.papergen.domain.PaperType.graduation);
            assertThat(template.getCurrentVersion()).isEqualTo("swufe-2026.1");
        });
        verify(versions, times(3)).save(any());
        var versionCaptor = org.mockito.ArgumentCaptor.forClass(TemplateVersion.class);
        verify(versions, atLeastOnce()).save(versionCaptor.capture());
        assertThat(versionCaptor.getAllValues()).anySatisfy(version -> {
            assertThat(version.getVersionNo()).isEqualTo("swufe-course-2026.1");
            assertThat(version.getStructureJson()).contains(
                    "cover", "report_summary", "summary_methods", "summary_best_performance",
                    "summary_word_count", "summary_code_lines", "body", "report_body", "references");
            assertThat(version.getStructureJson()).doesNotContain(
                    "course_purpose", "model_principles", "analysis_process", "course_summary");
            assertThat(version.getFormatJson()).contains(
                    "\"topMm\":20", "\"bottomMm\":4.3", "\"leftMm\":31.7", "\"rightMm\":31.7",
                    "\"enabled\":false");
        });
        assertThat(versionCaptor.getAllValues()).anySatisfy(version ->
        {
            assertThat(version.getVersionNo()).isEqualTo("swufe-2026.1");
            assertThat(version.getStructureJson())
                    .contains("originality", "abstract_zh", "keywords_zh", "abstract_en",
                            "keywords_en", "toc", "body", "references", "appendix",
                            "acknowledgements", "back_cover");
        });
        TemplateVersion graduationVersion = versionCaptor.getAllValues().stream()
                .filter(version -> "swufe-2026.1".equals(version.getVersionNo()))
                .findFirst()
                .orElseThrow();
        ObjectMapper objectMapper = new ObjectMapper();
        assertThat(new TemplateStructureCodec(objectMapper)
                .normalize(graduationVersion.getStructureJson())).isNotEmpty();
        assertThat(new TemplateFormatCodec(objectMapper)
                .decode(graduationVersion.getFormatJson())).isNotNull();
        assertThat(versionCaptor.getAllValues()).anySatisfy(version ->
                assertThat(version.getFormatJson())
                        .contains("\"topMm\":30", "\"bottomMm\":30", "\"leftMm\":30", "\"rightMm\":30",
                                "\"fontSizePt\":22", "\"fontSizePt\":15", "华文中宋"));
    }
}

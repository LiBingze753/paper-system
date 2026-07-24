package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperResource;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResourceReferenceProtectionTest {
    @TempDir Path storage;
    private PaperResourceRepository resources;
    private ResourceService service;

    @BeforeEach
    void setUp() {
        PaperRepository papers = mock(PaperRepository.class);
        PaperChapterRepository chapters = mock(PaperChapterRepository.class);
        resources = mock(PaperResourceRepository.class);
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        PaperResource image = new PaperResource();
        image.setId(7L);
        image.setPaperId(1L);
        image.setChapterId(2L);
        image.setStorageKey("image.png");
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        chapter.setContentJson("""
                {"type":"doc","content":[{"type":"image","attrs":{"resourceId":7}}]}
                """);
        when(resources.findById(7L)).thenReturn(Optional.of(image));
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(chapters.findByPaperIdOrderBySortOrderAsc(1L)).thenReturn(List.of(chapter));
        service = new ResourceService(papers, chapters, resources,
                new RichDocumentCodec(new ObjectMapper()), storage.toString());
        LoginUser user = new LoginUser();
        user.setId(10L);
        user.setRole(UserRole.student);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void refusesToDeleteAnImageStillReferencedByRichContent() {
        assertThatThrownBy(() -> service.delete(7L))
                .isInstanceOfSatisfying(BizException.class, error -> {
                    assertThat(error.getCode()).isEqualTo(409);
                    assertThat(error.getMessage()).contains("正文");
                });

        verify(resources, never()).delete(org.mockito.ArgumentMatchers.any());
    }
}

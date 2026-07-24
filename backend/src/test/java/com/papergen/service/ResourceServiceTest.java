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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResourceServiceTest {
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
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));
        when(resources.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new ResourceService(papers, chapters, resources,
                new RichDocumentCodec(new ObjectMapper()), storage.toString());
        LoginUser user = new LoginUser();
        user.setId(10L);
        user.setRole(UserRole.student);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    @AfterEach
    void clearAuth() { SecurityContextHolder.clearContext(); }

    @Test
    void storesValidPngUnderUuidStorageKey() {
        byte[] png = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 1};
        var file = new MockMultipartFile("file", "figure.png", "image/png", png);

        var result = service.upload(1L, 2L, file);

        assertThat(result.getOriginalName()).isEqualTo("figure.png");
        assertThat(result.getStorageKey()).matches("[0-9a-f-]{36}\\.png");
        assertThat(storage.resolve(result.getStorageKey())).exists();
    }

    @Test
    void rejectsFileWhoseBytesAreNotAnAllowedImage() {
        var file = new MockMultipartFile("file", "fake.png", "image/png", "not-png".getBytes());

        assertThatThrownBy(() -> service.upload(1L, 2L, file))
                .isInstanceOfSatisfying(BizException.class, e -> assertThat(e.getCode()).isEqualTo(400));
    }

    @Test
    void removesPhysicalFilesWhenPaperDeletionCommits() throws Exception {
        PaperResource image = new PaperResource();
        image.setStorageKey("orphan.png");
        Files.write(storage.resolve("orphan.png"), new byte[]{1});
        when(resources.findByPaperIdOrderByChapterIdAscIdAsc(1L)).thenReturn(List.of(image));

        service.preparePaperDeletion(1L);

        assertThat(storage.resolve("orphan.png")).doesNotExist();
    }
}

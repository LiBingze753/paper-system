package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ChapterUpdateRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChapterServiceTest {
    private PaperRepository papers;
    private PaperChapterRepository chapters;
    private ChapterService service;

    @BeforeEach
    void setUp() {
        papers = mock(PaperRepository.class);
        chapters = mock(PaperChapterRepository.class);
        service = new ChapterService(papers, chapters, mock(PaperResourceRepository.class),
                new RichDocumentCodec(new ObjectMapper()), mock(CitationService.class));
        LoginUser user = new LoginUser();
        user.setId(10L);
        user.setRole(UserRole.student);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    @AfterEach
    void clearAuth() { SecurityContextHolder.clearContext(); }

    @Test
    void savesChapterWhenVersionMatches() {
        Paper paper = paper();
        PaperChapter chapter = chapter();
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));
        when(chapters.saveAndFlush(chapter)).thenAnswer(invocation -> invocation.getArgument(0));
        ChapterUpdateRequest request = new ChapterUpdateRequest();
        request.setContent("第一段\n第二段");
        request.setLockVersion(2);

        PaperChapter result = service.update(1L, 2L, request);

        assertThat(result.getContent()).isEqualTo("第一段\n第二段");
    }

    @Test
    void rejectsStaleChapterVersionWithConflict() {
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper()));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter()));
        ChapterUpdateRequest request = new ChapterUpdateRequest();
        request.setContent("覆盖内容");
        request.setLockVersion(1);

        assertThatThrownBy(() -> service.update(1L, 2L, request))
                .isInstanceOfSatisfying(BizException.class, e -> assertThat(e.getCode()).isEqualTo(409));
    }

    private Paper paper() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        return paper;
    }

    private PaperChapter chapter() {
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        chapter.setLockVersion(2);
        chapter.setEditableFlag(true);
        return chapter;
    }
}

package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ChapterUpdateRequest;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChapterRichContentServiceTest {
    private PaperRepository papers;
    private PaperChapterRepository chapters;
    private PaperResourceRepository resources;
    private CitationService citations;
    private ChapterService service;

    @BeforeEach
    void setUp() {
        papers = mock(PaperRepository.class);
        chapters = mock(PaperChapterRepository.class);
        resources = mock(PaperResourceRepository.class);
        citations = mock(CitationService.class);
        service = new ChapterService(papers, chapters, resources,
                new RichDocumentCodec(new ObjectMapper()), citations);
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
    void savesCanonicalJsonPlainTextAndCitationRowsInOneUpdate() {
        PaperChapter chapter = editableChapter();
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(editablePaper()));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));
        when(chapters.saveAndFlush(chapter)).thenAnswer(invocation -> invocation.getArgument(0));
        PaperResource image = new PaperResource();
        image.setId(7L);
        image.setPaperId(1L);
        image.setChapterId(2L);
        image.setResourceType("image");
        when(resources.findById(7L)).thenReturn(Optional.of(image));
        ChapterUpdateRequest request = request("""
                {"type":"doc","content":[
                  {"type":"paragraph","content":[
                    {"type":"text","text":"Result "},
                    {"type":"citation","attrs":{"referenceId":9}}
                  ]},
                  {"type":"image","attrs":{"resourceId":7,"caption":"Figure 1"}}
                ]}
                """);

        PaperChapter saved = service.update(1L, 2L, request);

        assertThat(saved.getContentJson()).contains("\"referenceId\":9", "\"resourceId\":7");
        assertThat(saved.getContent()).isEqualTo("Result [9]\nFigure 1");
        verify(citations).sync(1L, 2L, saved.getContentJson());
    }

    @Test
    void upgradesLegacyPlainTextRequestsToStructuredContent() {
        PaperChapter chapter = editableChapter();
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(editablePaper()));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));
        when(chapters.saveAndFlush(chapter)).thenAnswer(invocation -> invocation.getArgument(0));
        ChapterUpdateRequest request = new ChapterUpdateRequest();
        request.setContent("legacy text");
        request.setLockVersion(3);

        PaperChapter saved = service.update(1L, 2L, request);

        assertThat(saved.getContent()).isEqualTo("legacy text");
        assertThat(saved.getContentJson()).contains("\"type\":\"doc\"", "legacy text");
        verify(citations).sync(1L, 2L, saved.getContentJson());
    }

    @Test
    void rejectsImagesOwnedByAnotherChapterBeforeSaving() {
        PaperChapter chapter = editableChapter();
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(editablePaper()));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));
        PaperResource foreignImage = new PaperResource();
        foreignImage.setId(7L);
        foreignImage.setPaperId(1L);
        foreignImage.setChapterId(99L);
        foreignImage.setResourceType("image");
        when(resources.findById(7L)).thenReturn(Optional.of(foreignImage));
        ChapterUpdateRequest request = request("""
                {"type":"doc","content":[{"type":"image","attrs":{"resourceId":7}}]}
                """);

        assertThatThrownBy(() -> service.update(1L, 2L, request))
                .isInstanceOfSatisfying(BizException.class, error -> assertThat(error.getCode()).isEqualTo(422));
        verify(chapters, never()).saveAndFlush(chapter);
        verify(citations, never()).sync(1L, 2L, request.getContentJson());
    }

    @Test
    void rejectsTemplateSectionsMarkedAsNotEditable() {
        PaperChapter chapter = editableChapter();
        chapter.setEditableFlag(false);
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(editablePaper()));
        when(chapters.findById(2L)).thenReturn(Optional.of(chapter));

        assertThatThrownBy(() -> service.update(1L, 2L, request(
                "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[]}]}")))
                .isInstanceOfSatisfying(BizException.class, error -> assertThat(error.getCode()).isEqualTo(403));
    }

    private ChapterUpdateRequest request(String contentJson) {
        ChapterUpdateRequest request = new ChapterUpdateRequest();
        request.setContentJson(contentJson);
        request.setContent("client supplied plain text must not win");
        request.setLockVersion(3);
        return request;
    }

    private Paper editablePaper() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        return paper;
    }

    private PaperChapter editableChapter() {
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        chapter.setLockVersion(3);
        chapter.setEditableFlag(true);
        return chapter;
    }
}

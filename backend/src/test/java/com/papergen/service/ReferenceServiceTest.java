package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ReferenceCreateRequest;
import com.papergen.dto.ReferenceReorderRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.Reference;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.CitationRepository;
import com.papergen.repository.ReferenceRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReferenceServiceTest {
    private PaperRepository paperRepository;
    private ReferenceRepository referenceRepository;
    private CitationRepository citationRepository;
    private ReferenceService service;

    @BeforeEach
    void setUp() {
        paperRepository = mock(PaperRepository.class);
        referenceRepository = mock(ReferenceRepository.class);
        citationRepository = mock(CitationRepository.class);
        service = new ReferenceService(paperRepository, referenceRepository, citationRepository);
        authenticate(10L, UserRole.student);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listReturnsReferencesInRepositoryOrderForOwner() {
        Paper paper = paper(1L, 10L, 20L, PaperStatus.draft);
        Reference second = reference(102L, 1L, 2, "Second");
        Reference first = reference(101L, 1L, 1, "First");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(referenceRepository.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(first, second));

        List<Reference> result = service.list(1L);

        assertEquals(List.of(first, second), result);
    }

    @Test
    void createAppendsAfterCurrentLastReference() {
        Paper paper = paper(1L, 10L, 20L, PaperStatus.draft);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(referenceRepository.findTopByPaperIdOrderByOrderNoDesc(1L))
                .thenReturn(Optional.of(reference(101L, 1L, 3, "Existing")));
        when(referenceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ReferenceCreateRequest request = request("Alice", "A useful paper");

        Reference created = service.create(1L, request);

        assertEquals(4, created.getOrderNo());
        assertEquals("Alice", created.getAuthors());
        assertEquals("A useful paper", created.getTitle());
    }

    @Test
    void mutationRejectsAssignedTeacherBecauseOnlyOwnerMayEdit() {
        authenticate(20L, UserRole.teacher);
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, 20L, PaperStatus.submitted)));

        BizException error = assertThrows(BizException.class,
                () -> service.create(1L, request("Alice", "Title")));

        assertEquals(403, error.getCode());
    }

    @Test
    void updateRejectsReferenceFromAnotherPaper() {
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, null, PaperStatus.draft)));
        when(referenceRepository.findById(9L)).thenReturn(Optional.of(reference(9L, 2L, 1, "Other")));

        BizException error = assertThrows(BizException.class,
                () -> service.update(1L, 9L, request("Alice", "Title")));

        assertEquals(404, error.getCode());
    }

    @Test
    void deleteCompactsFollowingOrderNumbers() {
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, null, PaperStatus.draft)));
        Reference first = reference(1L, 1L, 1, "First");
        Reference second = reference(2L, 1L, 2, "Second");
        Reference third = reference(3L, 1L, 3, "Third");
        when(referenceRepository.findById(2L)).thenReturn(Optional.of(second));
        when(referenceRepository.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(first, third));

        service.delete(1L, 2L);

        verify(referenceRepository).delete(second);
        assertEquals(2, third.getOrderNo());
        verify(referenceRepository, org.mockito.Mockito.times(2)).saveAllAndFlush(List.of(first, third));
    }

    @Test
    void deleteRejectsAReferenceStillUsedByChapterContent() {
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, null, PaperStatus.draft)));
        Reference used = reference(2L, 1L, 2, "Used");
        when(referenceRepository.findById(2L)).thenReturn(Optional.of(used));
        when(citationRepository.existsByReferenceId(2L)).thenReturn(true);

        BizException error = assertThrows(BizException.class, () -> service.delete(1L, 2L));

        assertEquals(409, error.getCode());
        verify(referenceRepository, org.mockito.Mockito.never()).delete(used);
    }

    @Test
    void reorderUsesExactIdSetAndProducesContiguousOrder() {
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, null, PaperStatus.draft)));
        Reference first = reference(1L, 1L, 1, "First");
        Reference second = reference(2L, 1L, 2, "Second");
        Reference third = reference(3L, 1L, 3, "Third");
        when(referenceRepository.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(first, second, third));
        ReferenceReorderRequest request = new ReferenceReorderRequest();
        request.setReferenceIds(List.of(3L, 1L, 2L));

        List<Reference> reordered = service.reorder(1L, request);

        assertEquals(List.of(third, first, second), reordered);
        assertEquals(1, third.getOrderNo());
        assertEquals(2, first.getOrderNo());
        assertEquals(3, second.getOrderNo());
        verify(referenceRepository, org.mockito.Mockito.times(2)).saveAllAndFlush(any());
    }

    @Test
    void reorderRejectsMissingOrDuplicateIds() {
        when(paperRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(paper(1L, 10L, null, PaperStatus.draft)));
        when(referenceRepository.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(
                reference(1L, 1L, 1, "First"),
                reference(2L, 1L, 2, "Second")
        ));
        ReferenceReorderRequest request = new ReferenceReorderRequest();
        request.setReferenceIds(List.of(1L, 1L));

        BizException error = assertThrows(BizException.class, () -> service.reorder(1L, request));

        assertEquals(400, error.getCode());
    }

    private void authenticate(Long id, UserRole role) {
        LoginUser user = new LoginUser();
        user.setId(id);
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.authorities()));
    }

    private Paper paper(Long id, Long studentId, Long teacherId, PaperStatus status) {
        Paper paper = new Paper();
        paper.setId(id);
        paper.setStudentId(studentId);
        paper.setTeacherId(teacherId);
        paper.setStatus(status);
        paper.setLocked(status == PaperStatus.submitted || status == PaperStatus.completed);
        return paper;
    }

    private Reference reference(Long id, Long paperId, int orderNo, String title) {
        Reference reference = new Reference();
        reference.setId(id);
        reference.setPaperId(paperId);
        reference.setAuthors("Author");
        reference.setTitle(title);
        reference.setOrderNo(orderNo);
        return reference;
    }

    private ReferenceCreateRequest request(String authors, String title) {
        ReferenceCreateRequest request = new ReferenceCreateRequest();
        request.setAuthors(authors);
        request.setTitle(title);
        request.setSource("Journal");
        request.setPublicationYear(2025);
        return request;
    }
}

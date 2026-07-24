package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.SnapshotSelectionVerifier;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.AnnotationCreateRequest;
import com.papergen.entity.Annotation;
import com.papergen.entity.Paper;
import com.papergen.entity.SubmissionSnapshot;
import com.papergen.repository.AnnotationRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperStatusLogRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.ReviewRecordRepository;
import com.papergen.repository.SubmissionSnapshotRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExactAnnotationServiceTest {
    private PaperService service;
    private PaperRepository papers;
    private SubmissionSnapshotRepository snapshots;
    private AnnotationRepository annotations;

    @BeforeEach
    void setUp() {
        papers = mock(PaperRepository.class);
        snapshots = mock(SubmissionSnapshotRepository.class);
        annotations = mock(AnnotationRepository.class);
        service = new PaperService(papers, snapshots, annotations, mock(ReviewRecordRepository.class),
                mock(PaperStatusLogRepository.class), new ObjectMapper(), mock(PaperTemplateRepository.class),
                mock(TemplateVersionRepository.class), mock(PaperSnapshotAssembler.class),
                new SnapshotSelectionVerifier(new ObjectMapper()));
        LoginUser teacher = new LoginUser();
        teacher.setId(88L);
        teacher.setRole(UserRole.teacher);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(teacher, null, teacher.authorities()));
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setStudentId(10L);
        paper.setTeacherId(88L);
        paper.setStatus(PaperStatus.submitted);
        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setPaperId(1L);
        snapshot.setVersion(3);
        snapshot.setContentJson("{\"chapters\":[{\"id\":12,\"content\":\"第一段正文。第二段结论。\"}]}");
        when(papers.findByIdForUpdate(1L)).thenReturn(Optional.of(paper));
        when(snapshots.findByPaperIdAndCurrentTrue(1L)).thenReturn(Optional.of(snapshot));
        when(annotations.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void storesServerVerifiedTextAndCanonicalSnapshotAnchor() {
        Annotation result = service.addAnnotation(request("第二段结论"));

        assertEquals("第二段结论", result.getSelectedText());
        assertThat(result.getAnchorJson()).contains("\"from\":6", "\"to\":11");
        assertEquals(3, result.getSnapshotVersion());
    }

    @Test
    void rejectsForgedTextEvenWhenOffsetsAreValid() {
        BizException error = assertThrows(BizException.class, () -> service.addAnnotation(request("伪造文本")));

        assertEquals(400, error.getCode());
    }

    private AnnotationCreateRequest request(String selectedText) {
        AnnotationCreateRequest request = new AnnotationCreateRequest();
        request.setPaperId(1L);
        request.setChapterId("12");
        request.setRangeStart(6);
        request.setRangeEnd(11);
        request.setSelectedText(selectedText);
        request.setContent("请补充论据");
        return request;
    }
}

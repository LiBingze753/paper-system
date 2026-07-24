package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.entity.Citation;
import com.papergen.entity.Reference;
import com.papergen.repository.CitationRepository;
import com.papergen.repository.ReferenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CitationServiceTest {
    private CitationRepository citations;
    private ReferenceRepository references;
    private CitationService service;

    @BeforeEach
    void setUp() {
        citations = mock(CitationRepository.class);
        references = mock(ReferenceRepository.class);
        service = new CitationService(citations, references, new RichDocumentCodec(new ObjectMapper()));
    }

    @Test
    void synchronizesEveryCitationOccurrenceWithStableJsonPathAnchors() {
        Reference reference = new Reference();
        reference.setId(9L);
        reference.setPaperId(1L);
        when(references.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(reference));
        String contentJson = """
                {"type":"doc","content":[
                  {"type":"paragraph","content":[
                    {"type":"citation","attrs":{"referenceId":9}},
                    {"type":"text","text":" and "},
                    {"type":"citation","attrs":{"referenceId":9}}
                  ]}
                ]}
                """;

        service.sync(1L, 2L, contentJson);

        ArgumentCaptor<List<Citation>> captor = ArgumentCaptor.forClass(List.class);
        InOrder persistenceOrder = inOrder(citations);
        persistenceOrder.verify(citations).deleteByChapterId(2L);
        persistenceOrder.verify(citations).flush();
        persistenceOrder.verify(citations).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()).extracting(Citation::getPaperId).containsOnly(1L);
        assertThat(captor.getValue()).extracting(Citation::getChapterId).containsOnly(2L);
        assertThat(captor.getValue()).extracting(Citation::getReferenceId).containsOnly(9L);
        assertThat(captor.getValue()).extracting(Citation::getAnchorPos)
                .containsExactly("content[0].content[0]", "content[0].content[2]");
    }

    @Test
    void rejectsReferencesThatDoNotBelongToThePaperWithoutDeletingExistingRows() {
        when(references.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of());
        String contentJson = """
                {"type":"doc","content":[
                  {"type":"paragraph","content":[{"type":"citation","attrs":{"referenceId":99}}]}
                ]}
                """;

        assertThatThrownBy(() -> service.sync(1L, 2L, contentJson))
                .isInstanceOfSatisfying(BizException.class, error -> assertThat(error.getCode()).isEqualTo(422));
        verify(citations, never()).deleteByChapterId(2L);
        verify(citations, never()).saveAll(org.mockito.ArgumentMatchers.any());
    }
}

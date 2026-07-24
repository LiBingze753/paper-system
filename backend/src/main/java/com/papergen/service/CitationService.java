package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.entity.Citation;
import com.papergen.repository.CitationRepository;
import com.papergen.repository.ReferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CitationService {
    private final CitationRepository citationRepository;
    private final ReferenceRepository referenceRepository;
    private final RichDocumentCodec richDocumentCodec;

    public CitationService(CitationRepository citationRepository,
                           ReferenceRepository referenceRepository,
                           RichDocumentCodec richDocumentCodec) {
        this.citationRepository = citationRepository;
        this.referenceRepository = referenceRepository;
        this.richDocumentCodec = richDocumentCodec;
    }

    @Transactional
    public void sync(Long paperId, Long chapterId, String contentJson) {
        List<RichDocumentCodec.CitationOccurrence> occurrences =
                richDocumentCodec.citationOccurrences(contentJson);
        Set<Long> allowedReferenceIds = referenceRepository
                .findByPaperIdOrderByOrderNoAsc(paperId).stream()
                .map(com.papergen.entity.Reference::getId)
                .collect(Collectors.toSet());
        Set<Long> requestedReferenceIds = occurrences.stream()
                .map(RichDocumentCodec.CitationOccurrence::referenceId)
                .collect(Collectors.toSet());
        if (!allowedReferenceIds.containsAll(requestedReferenceIds)) {
            throw new BizException(422, "正文包含不属于该论文的参考文献");
        }

        citationRepository.deleteByChapterId(chapterId);
        citationRepository.flush();
        if (occurrences.isEmpty()) {
            return;
        }
        List<Citation> rows = occurrences.stream().map(occurrence -> {
            Citation citation = new Citation();
            citation.setPaperId(paperId);
            citation.setChapterId(chapterId);
            citation.setReferenceId(occurrence.referenceId());
            citation.setAnchorPos(occurrence.anchorPosition());
            return citation;
        }).toList();
        citationRepository.saveAll(rows);
    }
}

package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ReferenceCreateRequest;
import com.papergen.document.ReferenceFormatter;
import com.papergen.dto.ReferenceReorderRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.Reference;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.CitationRepository;
import com.papergen.repository.ReferenceRepository;
import com.papergen.security.LoginUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ReferenceService {
    private final PaperRepository paperRepository;
    private final ReferenceRepository referenceRepository;
    private final CitationRepository citationRepository;
    private final ReferenceFormatter referenceFormatter;

    @Autowired
    public ReferenceService(PaperRepository paperRepository,
                            ReferenceRepository referenceRepository,
                            CitationRepository citationRepository,
                            ReferenceFormatter referenceFormatter) {
        this.paperRepository = paperRepository;
        this.referenceRepository = referenceRepository;
        this.citationRepository = citationRepository;
        this.referenceFormatter = referenceFormatter;
    }

    ReferenceService(PaperRepository paperRepository,
                     ReferenceRepository referenceRepository,
                     CitationRepository citationRepository) {
        this(paperRepository, referenceRepository, citationRepository, new ReferenceFormatter());
    }

    @Transactional(readOnly = true)
    public List<Reference> list(Long paperId) {
        requireReadablePaper(paperId);
        return referenceRepository.findByPaperIdOrderByOrderNoAsc(paperId);
    }

    @Transactional
    public Reference create(Long paperId, ReferenceCreateRequest request) {
        requireEditablePaper(paperId);
        int nextOrder = referenceRepository.findTopByPaperIdOrderByOrderNoDesc(paperId)
                .map(Reference::getOrderNo)
                .orElse(0) + 1;
        Reference reference = new Reference();
        reference.setPaperId(paperId);
        reference.setOrderNo(nextOrder);
        copyFields(request, reference);
        return referenceRepository.save(reference);
    }

    @Transactional
    public Reference update(Long paperId, Long referenceId, ReferenceCreateRequest request) {
        requireEditablePaper(paperId);
        Reference reference = findOwnedReference(paperId, referenceId);
        copyFields(request, reference);
        return referenceRepository.save(reference);
    }

    @Transactional
    public void delete(Long paperId, Long referenceId) {
        requireEditablePaper(paperId);
        Reference reference = findOwnedReference(paperId, referenceId);
        if (citationRepository.existsByReferenceId(referenceId)) {
            throw new BizException(409, "参考文献仍被正文引用，请先删除文内引用");
        }
        referenceRepository.delete(reference);
        referenceRepository.flush();

        List<Reference> remaining = referenceRepository.findByPaperIdOrderByOrderNoAsc(paperId);
        for (int index = 0; index < remaining.size(); index++) {
            remaining.get(index).setOrderNo(-(index + 1));
        }
        referenceRepository.saveAllAndFlush(remaining);
        for (int index = 0; index < remaining.size(); index++) {
            remaining.get(index).setOrderNo(index + 1);
        }
        referenceRepository.saveAllAndFlush(remaining);
    }

    @Transactional
    public List<Reference> reorder(Long paperId, ReferenceReorderRequest request) {
        requireEditablePaper(paperId);
        List<Reference> existing = referenceRepository.findByPaperIdOrderByOrderNoAsc(paperId);
        List<Long> requestedIds = request.getReferenceIds();
        Set<Long> uniqueIds = requestedIds == null ? Set.of() : new HashSet<>(requestedIds);
        Set<Long> existingIds = new HashSet<>(existing.stream().map(Reference::getId).toList());
        if (requestedIds == null || uniqueIds.size() != requestedIds.size() || !uniqueIds.equals(existingIds)) {
            throw new BizException(400, "排序必须包含当前论文的全部参考文献且不能重复");
        }

        Map<Long, Reference> byId = new HashMap<>();
        existing.forEach(reference -> byId.put(reference.getId(), reference));
        for (int index = 0; index < existing.size(); index++) {
            existing.get(index).setOrderNo(-(index + 1));
        }
        referenceRepository.saveAllAndFlush(existing);

        List<Reference> reordered = new ArrayList<>(requestedIds.size());
        for (int index = 0; index < requestedIds.size(); index++) {
            Reference reference = byId.get(requestedIds.get(index));
            reference.setOrderNo(index + 1);
            reordered.add(reference);
        }
        referenceRepository.saveAllAndFlush(reordered);
        return reordered;
    }

    private Paper requireReadablePaper(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        requireReadable(paper);
        return paper;
    }

    private void requireReadable(Paper paper) {
        LoginUser user = LoginUser.require();
        boolean readable = user.getRole() == UserRole.admin
                || (user.getRole() == UserRole.student && user.getId().equals(paper.getStudentId()))
                || (user.getRole() == UserRole.teacher
                    && user.getId().equals(paper.getTeacherId())
                    && (paper.getStatus() == PaperStatus.submitted
                        || paper.getStatus() == PaperStatus.completed));
        if (!readable) {
            throw new BizException(403, "无权访问该论文");
        }
    }

    private Paper requireEditablePaper(Long paperId) {
        Paper paper = paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        requireReadable(paper);
        LoginUser user = LoginUser.require();
        if (user.getRole() != UserRole.student || !user.getId().equals(paper.getStudentId())) {
            throw new BizException(403, "只有论文作者可以维护参考文献");
        }
        boolean editableStatus = paper.getStatus() == PaperStatus.draft
                || paper.getStatus() == PaperStatus.editing
                || paper.getStatus() == PaperStatus.returned;
        if (!editableStatus || Boolean.TRUE.equals(paper.getLocked())) {
            throw new BizException(409, "当前论文状态不允许修改参考文献");
        }
        return paper;
    }

    private Reference findOwnedReference(Long paperId, Long referenceId) {
        Reference reference = referenceRepository.findById(referenceId)
                .orElseThrow(() -> new BizException(404, "参考文献不存在"));
        if (!paperId.equals(reference.getPaperId())) {
            throw new BizException(404, "参考文献不存在");
        }
        return reference;
    }

    private void copyFields(ReferenceCreateRequest request, Reference reference) {
        reference.setReferenceType(referenceFormatter.normalizeType(request.getReferenceType()));
        reference.setAuthors(request.getAuthors().trim());
        reference.setTitle(request.getTitle().trim());
        reference.setSource(trimToNull(request.getSource()));
        reference.setPublicationYear(request.getPublicationYear());
        reference.setVolume(trimToNull(request.getVolume()));
        reference.setIssueNo(trimToNull(request.getIssueNo()));
        reference.setPages(trimToNull(request.getPages()));
        reference.setDoi(trimToNull(request.getDoi()));
        reference.setPublisher(trimToNull(request.getPublisher()));
        reference.setPublicationPlace(trimToNull(request.getPublicationPlace()));
        reference.setUrl(trimToNull(request.getUrl()));
        reference.setAccessedDate(trimToNull(request.getAccessedDate()));
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

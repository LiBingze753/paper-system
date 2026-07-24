package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.DocxPaperRenderer;
import com.papergen.document.CoursePaperComplianceValidator;
import com.papergen.document.PaperDocumentAssembler;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.entity.Paper;
import com.papergen.repository.PaperRepository;
import com.papergen.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocxExportService {
    private final PaperRepository paperRepository;
    private final PaperDocumentAssembler documentAssembler;
    private final DocxPaperRenderer renderer;
    private final CoursePaperComplianceValidator complianceValidator;

    public DocxExportService(PaperRepository paperRepository,
                             PaperDocumentAssembler documentAssembler,
                             DocxPaperRenderer renderer,
                             CoursePaperComplianceValidator complianceValidator) {
        this.paperRepository = paperRepository;
        this.documentAssembler = documentAssembler;
        this.renderer = renderer;
        this.complianceValidator = complianceValidator;
    }

    @Transactional(readOnly = true)
    public DocxExport export(Long paperId) {
        Paper paper = requireReadablePaper(paperId);
        var document = documentAssembler.assemble(paperId);
        complianceValidator.validateDocument(document);
        byte[] bytes = renderer.render(document);
        return new DocxExport(safeFilename(paper.getTitle()) + ".docx", bytes);
    }

    private Paper requireReadablePaper(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser user = LoginUser.require();
        boolean readable = user.getRole() == UserRole.admin
                || (user.getRole() == UserRole.student && user.getId().equals(paper.getStudentId()))
                || (user.getRole() == UserRole.teacher
                    && user.getId().equals(paper.getTeacherId())
                    && (paper.getStatus() == PaperStatus.submitted || paper.getStatus() == PaperStatus.completed));
        if (!readable) throw new BizException(403, "无权导出该论文");
        return paper;
    }

    private String safeFilename(String title) {
        String sanitized = title == null ? "" : title.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return sanitized.isBlank() ? "paper" : sanitized;
    }
}

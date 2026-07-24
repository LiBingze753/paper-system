package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.document.RichDocumentValidationException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ChapterUpdateRequest;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class ChapterService {
    private final PaperRepository paperRepository;
    private final PaperChapterRepository chapterRepository;
    private final PaperResourceRepository resourceRepository;
    private final RichDocumentCodec richDocumentCodec;
    private final CitationService citationService;

    public ChapterService(PaperRepository paperRepository,
                          PaperChapterRepository chapterRepository,
                          PaperResourceRepository resourceRepository,
                          RichDocumentCodec richDocumentCodec,
                          CitationService citationService) {
        this.paperRepository = paperRepository;
        this.chapterRepository = chapterRepository;
        this.resourceRepository = resourceRepository;
        this.richDocumentCodec = richDocumentCodec;
        this.citationService = citationService;
    }

    @Transactional
    public PaperChapter update(Long paperId, Long chapterId, ChapterUpdateRequest request) {
        Paper paper = paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (login.getRole() != UserRole.student || !login.getId().equals(paper.getStudentId())) {
            throw new BizException(403, "无权修改该论文");
        }
        if ((paper.getStatus() != PaperStatus.draft && paper.getStatus() != PaperStatus.returned)
                || Boolean.TRUE.equals(paper.getLocked())) {
            throw new BizException(403, "论文当前为只读状态");
        }
        PaperChapter chapter = chapterRepository.findById(chapterId)
                .filter(value -> paperId.equals(value.getPaperId()))
                .orElseThrow(() -> new BizException(404, "章节不存在"));
        if (!Objects.equals(chapter.getLockVersion(), request.getLockVersion())) {
            throw new BizException(409, "章节已被其他请求修改，请刷新后重试");
        }
        if (!chapter.isEditableFlag()) {
            throw new BizException(403, "该模板章节不允许编辑");
        }
        String normalized;
        try {
            normalized = richDocumentCodec.normalize(request.getContentJson(), request.getContent());
        } catch (RichDocumentValidationException exception) {
            throw new BizException(422, exception.getMessage());
        }
        validateResources(paperId, chapterId, normalized);
        citationService.sync(paperId, chapterId, normalized);
        chapter.setContentJson(normalized);
        chapter.setContent(richDocumentCodec.toPlainText(normalized));
        return chapterRepository.saveAndFlush(chapter);
    }

    private void validateResources(Long paperId, Long chapterId, String contentJson) {
        for (Long resourceId : richDocumentCodec.resourceIds(contentJson)) {
            boolean valid = resourceRepository.findById(resourceId)
                    .filter(resource -> paperId.equals(resource.getPaperId()))
                    .filter(resource -> chapterId.equals(resource.getChapterId()))
                    .filter(resource -> "image".equals(resource.getResourceType()))
                    .isPresent();
            if (!valid) {
                throw new BizException(422, "正文包含不属于该章节的图片");
            }
        }
    }
}

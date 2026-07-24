package com.papergen.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.entity.College;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.ReferenceRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class PaperDocumentAssembler {
    private final PaperRepository paperRepository;
    private final PaperChapterRepository chapterRepository;
    private final PaperResourceRepository resourceRepository;
    private final ReferenceRepository referenceRepository;
    private final TemplateVersionRepository versionRepository;
    private final PaperTemplateRepository templateRepository;
    private final SysUserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final RichDocumentCodec richDocumentCodec;
    private final TemplateStructureCodec structureCodec;
    private final TemplateFormatCodec formatCodec;
    private final ObjectMapper objectMapper;
    private final ReferenceFormatter referenceFormatter;

    @Autowired
    public PaperDocumentAssembler(PaperRepository paperRepository,
                                  PaperChapterRepository chapterRepository,
                                  PaperResourceRepository resourceRepository,
                                  ReferenceRepository referenceRepository,
                                  TemplateVersionRepository versionRepository,
                                  PaperTemplateRepository templateRepository,
                                  SysUserRepository userRepository,
                                  CollegeRepository collegeRepository,
                                  RichDocumentCodec richDocumentCodec,
                                  TemplateStructureCodec structureCodec,
                                  TemplateFormatCodec formatCodec,
                                  ObjectMapper objectMapper,
                                  ReferenceFormatter referenceFormatter) {
        this.paperRepository = paperRepository;
        this.chapterRepository = chapterRepository;
        this.resourceRepository = resourceRepository;
        this.referenceRepository = referenceRepository;
        this.versionRepository = versionRepository;
        this.templateRepository = templateRepository;
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.richDocumentCodec = richDocumentCodec;
        this.structureCodec = structureCodec;
        this.formatCodec = formatCodec;
        this.objectMapper = objectMapper;
        this.referenceFormatter = referenceFormatter;
    }

    PaperDocumentAssembler(PaperRepository paperRepository,
                           PaperChapterRepository chapterRepository,
                           PaperResourceRepository resourceRepository,
                           ReferenceRepository referenceRepository,
                           TemplateVersionRepository versionRepository,
                           PaperTemplateRepository templateRepository,
                           SysUserRepository userRepository,
                           CollegeRepository collegeRepository,
                           RichDocumentCodec richDocumentCodec,
                           TemplateStructureCodec structureCodec,
                           TemplateFormatCodec formatCodec,
                           ObjectMapper objectMapper) {
        this(paperRepository, chapterRepository, resourceRepository, referenceRepository, versionRepository,
                templateRepository, userRepository, collegeRepository, richDocumentCodec, structureCodec,
                formatCodec, objectMapper, new ReferenceFormatter());
    }

    @Transactional(readOnly = true)
    public PaperDocumentModel assemble(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        TemplateVersion version = versionRepository.findById(paper.getTemplateVersionId())
                .orElseThrow(() -> new BizException(500, "论文模板版本不存在"));
        PaperTemplate template = templateRepository.findById(version.getTemplateId())
                .orElseThrow(() -> new BizException(500, "论文模板不存在"));
        SysUser student = userRepository.findById(paper.getStudentId())
                .orElseThrow(() -> new BizException(500, "论文学生不存在"));
        String collegeName = student.getCollegeId() == null ? "" : collegeRepository.findById(student.getCollegeId())
                .map(College::getName).orElse("");
        String teacherName = paper.getTeacherId() == null ? "" : userRepository.findById(paper.getTeacherId())
                .map(SysUser::getName).orElse("");

        JsonNode structure;
        TemplateFormat format;
        try {
            structure = structureCodec.normalize(objectMapper.readTree(version.getStructureJson()));
            format = formatCodec.decode(objectMapper.readTree(version.getFormatJson()));
        } catch (JsonProcessingException | TemplateValidationException exception) {
            throw new BizException(500, "论文冻结模板数据损坏");
        }

        List<PaperDocumentModel.ChapterItem> chapters = chapterRepository
                .findByPaperIdOrderBySortOrderAsc(paperId).stream()
                .map(this::chapterItem)
                .toList();
        List<PaperDocumentModel.ResourceItem> resources = resourceRepository
                .findByPaperIdOrderByChapterIdAscIdAsc(paperId).stream()
                .map(resource -> new PaperDocumentModel.ResourceItem(resource.getId(), resource.getChapterId(),
                        resource.getMimeType(), resource.getOriginalName(), resource.getStorageKey(), resource.getCaption()))
                .toList();
        List<PaperDocumentModel.ReferenceItem> references = referenceRepository
                .findByPaperIdOrderByOrderNoAsc(paperId).stream()
                .map(reference -> new PaperDocumentModel.ReferenceItem(reference.getId(), reference.getAuthors(),
                        reference.getTitle(), reference.getSource(), reference.getPublicationYear(), reference.getVolume(),
                        reference.getIssueNo(), reference.getPages(), reference.getDoi(), reference.getOrderNo(),
                        reference.getReferenceType(), reference.getPublisher(), reference.getPublicationPlace(),
                        reference.getUrl(), reference.getAccessedDate(), referenceFormatter.format(reference)))
                .toList();
        Map<Long, Integer> numbers = new LinkedHashMap<>();
        for (int index = 0; index < references.size(); index++) numbers.put(references.get(index).id(), index + 1);

        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(paper.getId(), paper.getTitle(), template.getPaperType(),
                        paper.getStatus(), student.getName(), collegeName, teacherName, paper.getTitleEn(),
                        paper.getMajorName(), paper.getStudentNumber(), paper.getGradeName(), paper.getWorkType(),
                        paper.getCompletionYear(), paper.getCompletionMonth(), paper.getCourseName(),
                        paper.getAcademicYear(), paper.getSemester()),
                new PaperDocumentModel.TemplateInfo(template.getId(), version.getId(), version.getVersionNo(), structure),
                format, chapters, resources, references, Map.copyOf(numbers));
    }

    private PaperDocumentModel.ChapterItem chapterItem(PaperChapter chapter) {
        try {
            String normalized = richDocumentCodec.normalize(chapter.getContentJson(), chapter.getContent());
            return new PaperDocumentModel.ChapterItem(chapter.getId(), chapter.getParentId(), chapter.getLevelNo(),
                    chapter.getSortOrder(), chapter.getTitle(), chapter.getSectionKey(), objectMapper.readTree(normalized),
                    chapter.isRequiredFlag(), chapter.isEditableFlag());
        } catch (JsonProcessingException | RichDocumentValidationException exception) {
            throw new BizException(500, "章节结构化正文损坏: " + chapter.getTitle());
        }
    }
}

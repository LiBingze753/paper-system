package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.TemplateStructureCodec;
import com.papergen.document.TemplateValidationException;
import com.papergen.entity.Paper;
import com.papergen.entity.College;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperResource;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.entity.SysUser;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.repository.SysUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds the one canonical, server-owned representation used by detail and submission snapshots. */
@Component
public class PaperSnapshotAssembler {
    private final PaperRepository paperRepository;
    private final PaperChapterRepository chapterRepository;
    private final PaperResourceRepository resourceRepository;
    private final TemplateVersionRepository versionRepository;
    private final PaperTemplateRepository templateRepository;
    private final SysUserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final JdbcTemplate jdbcTemplate;
    private final RichDocumentCodec richDocumentCodec;
    private final TemplateStructureCodec structureCodec;
    private final TemplateFormatCodec formatCodec;
    private final Path storageRoot;

    public PaperSnapshotAssembler(PaperRepository paperRepository,
                                  PaperChapterRepository chapterRepository,
                                  PaperResourceRepository resourceRepository,
                                  TemplateVersionRepository versionRepository,
                                  PaperTemplateRepository templateRepository,
                                  SysUserRepository userRepository,
                                  CollegeRepository collegeRepository,
                                  JdbcTemplate jdbcTemplate,
                                  RichDocumentCodec richDocumentCodec,
                                  TemplateStructureCodec structureCodec,
                                  TemplateFormatCodec formatCodec,
                                  @Value("${PAPER_STORAGE_DIR:./storage}") String storageDirectory) {
        this.paperRepository = paperRepository;
        this.chapterRepository = chapterRepository;
        this.resourceRepository = resourceRepository;
        this.versionRepository = versionRepository;
        this.templateRepository = templateRepository;
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.richDocumentCodec = richDocumentCodec;
        this.structureCodec = structureCodec;
        this.formatCodec = formatCodec;
        this.storageRoot = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> assemble(Long paperId) {
        return assemble(paperId, false);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> assembleForSnapshot(Long paperId) {
        return assemble(paperId, true);
    }

    private Map<String, Object> assemble(Long paperId, boolean embedResourceContent) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        TemplateVersion version = versionRepository.findById(paper.getTemplateVersionId())
                .orElseThrow(() -> new BizException(500, "论文模板版本不存在"));
        PaperTemplate template = templateRepository.findById(version.getTemplateId())
                .orElseThrow(() -> new BizException(500, "论文模板不存在"));

        SysUser student = userRepository.findById(paper.getStudentId())
                .orElseThrow(() -> new BizException(500, "\u8bba\u6587\u5b66\u751f\u4e0d\u5b58\u5728"));
        String collegeName = student.getCollegeId() == null ? "" : collegeRepository.findById(student.getCollegeId())
                .map(College::getName).orElse("");

        Map<Long, List<PaperResource>> resources = resourceRepository
                .findByPaperIdOrderByChapterIdAscIdAsc(paperId).stream()
                .collect(Collectors.groupingBy(PaperResource::getChapterId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> chapterMaps = new ArrayList<>();
        for (PaperChapter chapter : chapterRepository.findByPaperIdOrderBySortOrderAsc(paperId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", chapter.getId());
            item.put("parentId", chapter.getParentId());
            item.put("levelNo", chapter.getLevelNo());
            item.put("sortOrder", chapter.getSortOrder());
            item.put("title", chapter.getTitle());
            item.put("sectionKey", chapter.getSectionKey());
            item.put("content", chapter.getContent());
            item.put("contentJson", richDocumentCodec.normalize(chapter.getContentJson(), chapter.getContent()));
            item.put("required", chapter.isRequiredFlag());
            item.put("editable", chapter.isEditableFlag());
            item.put("lockVersion", chapter.getLockVersion());
            item.put("resources", resources.getOrDefault(chapter.getId(), List.of()).stream()
                    .map(resource -> resourceMap(resource, embedResourceContent)).toList());
            chapterMaps.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> canonicalPaper = paperMap(paper, template, version);
        canonicalPaper.put("studentName", student.getName());
        canonicalPaper.put("collegeName", collegeName);
        result.put("paper", canonicalPaper);
        result.put("template", templateMap(template, version));
        result.put("chapters", chapterMaps);
        result.put("references", references(paperId));
        return result;
    }

    private Map<String, Object> templateMap(PaperTemplate template, TemplateVersion version) {
        try {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", template.getId());
            item.put("versionId", version.getId());
            item.put("version", version.getVersionNo());
            item.put("structure", structureCodec.normalize(version.getStructureJson()));
            item.put("format", formatCodec.toJsonNode(formatCodec.decode(version.getFormatJson())));
            return item;
        } catch (TemplateValidationException exception) {
            throw new BizException(500, "论文冻结模板数据损坏");
        }
    }

    private List<Map<String, Object>> references(Long paperId) {
        return jdbcTemplate.query("""
                        SELECT id, authors, title, reference_type, source, publication_year, volume, issue_no,
                               pages, doi, publisher, publication_place, url, accessed_date, order_no
                        FROM ref_reference WHERE paper_id = ? ORDER BY order_no ASC
                        """, (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", rs.getLong("id"));
                    item.put("authors", rs.getString("authors"));
                    item.put("title", rs.getString("title"));
                    item.put("referenceType", rs.getString("reference_type"));
                    item.put("source", rs.getString("source"));
                    item.put("publicationYear", rs.getObject("publication_year"));
                    item.put("volume", rs.getString("volume"));
                    item.put("issueNo", rs.getString("issue_no"));
                    item.put("pages", rs.getString("pages"));
                    item.put("doi", rs.getString("doi"));
                    item.put("publisher", rs.getString("publisher"));
                    item.put("publicationPlace", rs.getString("publication_place"));
                    item.put("url", rs.getString("url"));
                    item.put("accessedDate", rs.getString("accessed_date"));
                    item.put("orderNo", rs.getInt("order_no"));
                    return item;
                }, paperId);
    }

    static Map<String, Object> paperMap(Paper paper, PaperTemplate template, TemplateVersion version) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", paper.getId());
        item.put("title", paper.getTitle());
        item.put("titleEn", paper.getTitleEn());
        item.put("majorName", paper.getMajorName());
        item.put("studentNumber", paper.getStudentNumber());
        item.put("gradeName", paper.getGradeName());
        item.put("courseName", paper.getCourseName());
        item.put("academicYear", paper.getAcademicYear());
        item.put("semester", paper.getSemester());
        item.put("workType", paper.getWorkType());
        item.put("completionYear", paper.getCompletionYear());
        item.put("completionMonth", paper.getCompletionMonth());
        item.put("studentId", paper.getStudentId());
        item.put("teacherId", paper.getTeacherId());
        item.put("templateId", template.getId());
        item.put("templateVersionId", version.getId());
        item.put("templateVersion", version.getVersionNo());
        item.put("paperType", template.getPaperType());
        item.put("status", paper.getStatus());
        item.put("locked", paper.getLocked());
        item.put("lockVersion", paper.getLockVersion());
        item.put("submittedAt", paper.getSubmittedAt());
        item.put("createdAt", paper.getCreatedAt());
        item.put("updatedAt", paper.getUpdatedAt());
        return item;
    }

    private Map<String, Object> resourceMap(PaperResource resource, boolean embedContent) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", resource.getId());
        item.put("paperId", resource.getPaperId());
        item.put("chapterId", resource.getChapterId());
        item.put("resourceType", resource.getResourceType());
        item.put("originalName", resource.getOriginalName());
        item.put("mimeType", resource.getMimeType());
        item.put("sizeBytes", resource.getSizeBytes());
        item.put("caption", resource.getCaption());
        if (embedContent) {
            item.put("contentBase64", readResourceBase64(resource));
        }
        return item;
    }

    private String readResourceBase64(PaperResource resource) {
        if (resource.getStorageKey() == null || resource.getStorageKey().isBlank()) {
            throw new BizException(500, "图片存储键不存在");
        }
        Path path = storageRoot.resolve(resource.getStorageKey()).normalize();
        if (!path.startsWith(storageRoot)) {
            throw new BizException(500, "图片存储路径非法");
        }
        try {
            return Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (IOException e) {
            throw new BizException(500, "图片文件不存在，无法生成不可变提交快照");
        }
    }
}

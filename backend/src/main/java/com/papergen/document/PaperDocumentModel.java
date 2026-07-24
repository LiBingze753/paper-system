package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;

import java.util.List;
import java.util.Map;

public record PaperDocumentModel(
        PaperInfo paper,
        TemplateInfo template,
        TemplateFormat format,
        List<ChapterItem> chapters,
        List<ResourceItem> resources,
        List<ReferenceItem> references,
        Map<Long, Integer> referenceNumbers) {

    public record PaperInfo(
            Long id,
            String title,
            PaperType paperType,
            PaperStatus status,
            String studentName,
            String collegeName,
            String teacherName,
            String titleEn,
            String majorName,
            String studentNumber,
            String gradeName,
            String workType,
            Integer completionYear,
            Integer completionMonth,
            String courseName,
            String academicYear,
            String semester) {
        public PaperInfo(Long id, String title, PaperType paperType, PaperStatus status,
                         String studentName, String collegeName, String teacherName) {
            this(id, title, paperType, status, studentName, collegeName, teacherName,
                    "", "", "", "", "THESIS", null, null, "", "", "");
        }

        public PaperInfo(Long id, String title, PaperType paperType, PaperStatus status,
                         String studentName, String collegeName, String teacherName, String titleEn,
                         String majorName, String studentNumber, String gradeName, String workType,
                         Integer completionYear, Integer completionMonth) {
            this(id, title, paperType, status, studentName, collegeName, teacherName, titleEn, majorName,
                    studentNumber, gradeName, workType, completionYear, completionMonth, "", "", "");
        }
    }

    public record TemplateInfo(Long templateId, Long versionId, String version, JsonNode structure) { }

    public record ChapterItem(
            Long id,
            Long parentId,
            int level,
            int sortOrder,
            String title,
            String sectionKey,
            JsonNode content,
            boolean required,
            boolean editable) {
        public ChapterItem(Long id, Long parentId, int level, int sortOrder, String title,
                           JsonNode content, boolean required, boolean editable) {
            this(id, parentId, level, sortOrder, title, null, content, required, editable);
        }
    }

    public record ResourceItem(
            Long id,
            Long chapterId,
            String mimeType,
            String originalName,
            String storageKey,
            String caption) { }

    public record ReferenceItem(
            Long id,
            String authors,
            String title,
            String source,
            Integer publicationYear,
            String volume,
            String issueNo,
            String pages,
            String doi,
            int orderNo,
            String referenceType,
            String publisher,
            String publicationPlace,
            String url,
            String accessedDate,
            String formatted) {
        public ReferenceItem(Long id, String authors, String title, String source, Integer publicationYear,
                             String volume, String issueNo, String pages, String doi, int orderNo) {
            this(id, authors, title, source, publicationYear, volume, issueNo, pages, doi, orderNo,
                    "J", null, null, null, null, null);
        }
    }
}

package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoursePaperComplianceValidatorTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final CoursePaperComplianceValidator validator = new CoursePaperComplianceValidator(new RichDocumentCodec(mapper));

    @Test
    void rejectsFormalCourseDocumentWithMissingCourseNameAndSection() throws Exception {
        PaperDocumentModel complete = formalModel();
        PaperDocumentModel incomplete = new PaperDocumentModel(
                info(""), complete.template(), complete.format(), complete.chapters().subList(1, complete.chapters().size()),
                List.of(), List.of(), Map.of());

        BizException error = assertThrows(BizException.class, () -> validator.validateDocument(incomplete));

        assertEquals(422, error.getCode());
        assertTrue(error.getMessage().contains("\u8bfe\u7a0b\u540d\u79f0"));
        assertTrue(error.getMessage().contains("summary_methods"));
    }

    @Test
    void acceptsCompleteFormalCourseDocumentAndSkipsLegacyAndGraduation() throws Exception {
        assertEquals(List.of(
                        "summary_methods", "summary_best_performance", "summary_word_count",
                        "summary_code_lines", "report_body"),
                CoursePaperComplianceValidator.REQUIRED_SECTION_KEYS);
        assertDoesNotThrow(() -> validator.validateDocument(formalModel()));
        assertDoesNotThrow(() -> validator.validateDocument(withoutRequirements("swufe-course-2026.0", PaperType.course)));
        assertDoesNotThrow(() -> validator.validateDocument(withoutRequirements("swufe-course-2026.1", PaperType.graduation)));
    }

    @Test
    void rejectsCanonicalFormalCourseSnapshotWithMissingMetadataAndRichContent() {
        Map<String, Object> snapshot = snapshot("", true);

        BizException error = assertThrows(BizException.class, () -> validator.validateSnapshot(snapshot));

        assertEquals(422, error.getCode());
        assertTrue(error.getMessage().contains("\u8bfe\u7a0b\u540d\u79f0"));
        assertTrue(error.getMessage().contains("summary_methods"));
    }

    @Test
    void acceptsCompleteCanonicalFormalCourseSnapshot() {
        assertDoesNotThrow(() -> validator.validateSnapshot(snapshot("Java", false)));
    }

    @Test
    void rejectsNonTextBlocksInFormalCourseSummaryForDocumentAndSnapshot() throws Exception {
        PaperDocumentModel complete = formalModel();
        List<PaperDocumentModel.ChapterItem> chapters = new ArrayList<>(complete.chapters());
        PaperDocumentModel.ChapterItem summary = chapters.get(0);
        chapters.set(0, new PaperDocumentModel.ChapterItem(
                summary.id(), summary.parentId(), summary.level(), summary.sortOrder(),
                summary.title(), summary.sectionKey(),
                mapper.readTree("""
                        {"type":"doc","content":[
                          {"type":"paragraph","content":[
                            {"type":"text","text":"看似有效的摘要"},
                            {"type":"image","attrs":{"resourceId":9,"caption":"嵌套摘要图片","alignment":"center","widthPercent":80}}
                          ]}
                        ]}
                        """),
                summary.required(), summary.editable()));
        PaperDocumentModel invalidDocument = new PaperDocumentModel(
                complete.paper(), complete.template(), complete.format(), chapters,
                List.of(), List.of(), Map.of());

        BizException documentError = assertThrows(
                BizException.class, () -> validator.validateDocument(invalidDocument));
        assertEquals(422, documentError.getCode());
        assertTrue(documentError.getMessage().contains("摘要仅支持文本"));
        assertTrue(documentError.getMessage().contains("summary_methods"));

        Map<String, Object> invalidSnapshot = snapshot("Java", false);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> snapshotChapters =
                (List<Map<String, Object>>) invalidSnapshot.get("chapters");
        snapshotChapters.get(0).put("contentJson", """
                {"type":"doc","content":[
                  {"type":"heading","attrs":{"level":2},"content":[
                    {"type":"text","text":"看似有效的快照摘要"},
                    {"type":"image","attrs":{"resourceId":9,"caption":"快照嵌套图片","alignment":"center","widthPercent":80}}
                  ]}
                ]}
                """);

        BizException snapshotError = assertThrows(
                BizException.class, () -> validator.validateSnapshot(invalidSnapshot));
        assertEquals(422, snapshotError.getCode());
        assertTrue(snapshotError.getMessage().contains("摘要仅支持文本"));
        assertTrue(snapshotError.getMessage().contains("summary_methods"));
    }

    private PaperDocumentModel formalModel() throws Exception {
        List<PaperDocumentModel.ChapterItem> chapters = new ArrayList<>();
        for (String key : List.of(
                "summary_methods", "summary_best_performance", "summary_word_count",
                "summary_code_lines", "report_body")) {
            chapters.add(new PaperDocumentModel.ChapterItem(1L, null, 1, chapters.size(), key, key,
                    mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"body\"}]}]}"), true, true));
        }
        return new PaperDocumentModel(info("Java"),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "swufe-course-2026.1", mapper.readTree("[]")),
                new TemplateFormatCodec(mapper).defaults(), chapters, List.of(), List.of(), Map.of());
    }

    private PaperDocumentModel withoutRequirements(String version, PaperType type) throws Exception {
        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "", type, PaperStatus.draft, "", "", ""),
                new PaperDocumentModel.TemplateInfo(1L, 1L, version, mapper.readTree("[]")),
                new TemplateFormatCodec(mapper).defaults(), List.of(), List.of(), List.of(), Map.of());
    }

    private PaperDocumentModel.PaperInfo info(String courseName) {
        return new PaperDocumentModel.PaperInfo(1L, "title", PaperType.course, PaperStatus.draft,
                "student", "college", "teacher", "", "major", "20250001", "2025", "COURSE", null, null,
                courseName, "2025-2026", "Spring");
    }

    private Map<String, Object> snapshot(String courseName, boolean blankFirstChapter) {
        List<Map<String, Object>> chapters = new ArrayList<>();
        for (String key : List.of(
                "summary_methods", "summary_best_performance", "summary_word_count",
                "summary_code_lines", "report_body")) {
            Map<String, Object> chapter = new LinkedHashMap<>();
            chapter.put("sectionKey", key);
            chapter.put("editable", true);
            chapter.put("contentJson", blankFirstChapter && chapters.isEmpty()
                    ? "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}"
                    : "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"body\"}]}]}");
            chapters.add(chapter);
        }
        Map<String, Object> paper = new LinkedHashMap<>();
        paper.put("paperType", PaperType.course);
        paper.put("templateVersion", "swufe-course-2026.1");
        paper.put("title", "title");
        paper.put("studentName", "student");
        paper.put("collegeName", "college");
        paper.put("studentNumber", "20250001");
        paper.put("gradeName", "2025");
        paper.put("majorName", "major");
        paper.put("courseName", courseName);
        paper.put("academicYear", "2025-2026");
        paper.put("semester", "Spring");
        return Map.of(
                "paper", paper,
                "template", Map.of("version", "swufe-course-2026.1"),
                "chapters", chapters);
    }
}

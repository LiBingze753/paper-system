package com.papergen.document;

import com.papergen.common.BizException;
import com.papergen.domain.PaperType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Enforces the immutable SWUFE course-paper contract only at formal boundaries. */
@Component
public class CoursePaperComplianceValidator {
    public static final String FORMAL_TEMPLATE_VERSION = "swufe-course-2026.1";
    public static final List<String> REQUIRED_SECTION_KEYS = List.of(
            "summary_methods", "summary_best_performance", "summary_word_count", "summary_code_lines",
            "report_body");
    public static final List<String> SUMMARY_SECTION_KEYS = REQUIRED_SECTION_KEYS.subList(0, 4);

    private static final Map<String, String> DOCUMENT_FIELDS = Map.ofEntries(
            Map.entry("title", "论文题目"), Map.entry("studentName", "学生姓名"),
            Map.entry("collegeName", "学院"), Map.entry("studentNumber", "学号"),
            Map.entry("gradeName", "年级"), Map.entry("majorName", "专业"),
            Map.entry("courseName", "课程名称"), Map.entry("academicYear", "学年"),
            Map.entry("semester", "学期"));
    private static final Map<String, String> SNAPSHOT_FIELDS = Map.ofEntries(
            Map.entry("studentName", "\u5b66\u751f\u59d3\u540d"), Map.entry("collegeName", "\u5b66\u9662"),
            Map.entry("title", "论文题目"), Map.entry("studentNumber", "学号"),
            Map.entry("gradeName", "年级"), Map.entry("majorName", "专业"),
            Map.entry("courseName", "课程名称"), Map.entry("academicYear", "学年"),
            Map.entry("semester", "学期"));
    private static final Map<String, String> SECTION_LABELS = Map.ofEntries(
            Map.entry("summary_methods", "摘要-实验方法(summary_methods)"),
            Map.entry("summary_best_performance", "摘要-最佳成绩(summary_best_performance)"),
            Map.entry("summary_word_count", "摘要-字数(summary_word_count)"),
            Map.entry("summary_code_lines", "摘要-代码行数(summary_code_lines)"),
            Map.entry("report_body", "报告正文(report_body)"));

    private final RichDocumentCodec richDocumentCodec;

    public CoursePaperComplianceValidator(RichDocumentCodec richDocumentCodec) {
        this.richDocumentCodec = richDocumentCodec;
    }

    public void validateDocument(PaperDocumentModel document) {
        if (!isFormalCourse(document.paper().paperType(), document.template().version())) return;
        List<String> missing = new ArrayList<>();
        PaperDocumentModel.PaperInfo paper = document.paper();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("title", paper.title()); values.put("studentName", paper.studentName());
        values.put("collegeName", paper.collegeName()); values.put("studentNumber", paper.studentNumber());
        values.put("gradeName", paper.gradeName()); values.put("majorName", paper.majorName());
        values.put("courseName", paper.courseName()); values.put("academicYear", paper.academicYear());
        values.put("semester", paper.semester());
        collectMissingFields(values, DOCUMENT_FIELDS, missing);
        Map<String, PaperDocumentModel.ChapterItem> chapters = new LinkedHashMap<>();
        for (PaperDocumentModel.ChapterItem chapter : document.chapters()) {
            if (chapter.editable() && REQUIRED_SECTION_KEYS.contains(chapter.sectionKey())) chapters.put(chapter.sectionKey(), chapter);
        }
        List<String> invalidSummary = new ArrayList<>();
        for (String key : REQUIRED_SECTION_KEYS) {
            PaperDocumentModel.ChapterItem chapter = chapters.get(key);
            if (chapter == null || isBlank(chapter.content() == null ? null : richDocumentCodec.toPlainText(chapter.content().toString()))) {
                missing.add(SECTION_LABELS.get(key));
            } else if (SUMMARY_SECTION_KEYS.contains(key)
                    && !richDocumentCodec.containsOnlyTextBlocks(chapter.content().toString())) {
                invalidSummary.add(SECTION_LABELS.get(key));
            }
        }
        rejectIfMissing(missing);
        rejectInvalidSummary(invalidSummary);
    }

    public void validateSnapshot(Map<String, Object> snapshot) {
        Map<String, Object> paper = map(snapshot.get("paper"));
        Map<String, Object> template = map(snapshot.get("template"));
        Object paperType = paper.get("paperType");
        String version = string(template.get("version"));
        if (isBlank(version)) version = string(paper.get("templateVersion"));
        if (!isFormalCourse(paperType, version)) return;
        List<String> missing = new ArrayList<>();
        Map<String, String> values = new LinkedHashMap<>();
        for (String key : SNAPSHOT_FIELDS.keySet()) values.put(key, string(paper.get(key)));
        collectMissingFields(values, SNAPSHOT_FIELDS, missing);
        Map<String, Map<String, Object>> chapters = new LinkedHashMap<>();
        Object rawChapters = snapshot.get("chapters");
        if (rawChapters instanceof List<?> list) {
            for (Object raw : list) {
                Map<String, Object> chapter = map(raw);
                String key = string(chapter.get("sectionKey"));
                if (REQUIRED_SECTION_KEYS.contains(key) && Boolean.TRUE.equals(chapter.get("editable"))) chapters.put(key, chapter);
            }
        }
        List<String> invalidSummary = new ArrayList<>();
        for (String key : REQUIRED_SECTION_KEYS) {
            Map<String, Object> chapter = chapters.get(key);
            if (chapter == null || isBlank(chapterText(chapter))) {
                missing.add(SECTION_LABELS.get(key));
            } else if (SUMMARY_SECTION_KEYS.contains(key)
                    && !richDocumentCodec.containsOnlyTextBlocks(string(chapter.get("contentJson")))) {
                invalidSummary.add(SECTION_LABELS.get(key));
            }
        }
        rejectIfMissing(missing);
        rejectInvalidSummary(invalidSummary);
    }

    private String chapterText(Map<String, Object> chapter) {
        String contentJson = string(chapter.get("contentJson"));
        if (isBlank(contentJson)) return "";
        return richDocumentCodec.toPlainText(contentJson);
    }

    private boolean isFormalCourse(Object paperType, String version) {
        boolean course = paperType == PaperType.course || "course".equalsIgnoreCase(string(paperType));
        return course && FORMAL_TEMPLATE_VERSION.equals(version);
    }

    private void collectMissingFields(Map<String, String> values, Map<String, String> labels, List<String> missing) {
        for (Map.Entry<String, String> entry : labels.entrySet()) if (isBlank(values.get(entry.getKey()))) missing.add(entry.getValue());
    }

    private void rejectIfMissing(List<String> missing) {
        if (!missing.isEmpty()) throw new BizException(422, "课程论文缺少必填内容：" + String.join("、", missing));
    }

    private void rejectInvalidSummary(List<String> invalid) {
        if (!invalid.isEmpty()) {
            throw new BizException(422, "课程论文摘要仅支持文本内容：" + String.join("、", invalid));
        }
    }

    private Map<String, Object> map(Object value) {
        if (!(value instanceof Map<?, ?> raw)) return Map.of();
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            if (entry.getKey() instanceof String key) result.put(key, entry.getValue());
        }
        return result;
    }

    private String string(Object value) { return value == null ? "" : String.valueOf(value); }
    private boolean isBlank(String value) { return value == null || value.isBlank(); }
}

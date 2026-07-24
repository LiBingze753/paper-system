package db.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class V7__course_paper_free_headings extends BaseJavaMigration {
    private static final String FORMAL_VERSION = "swufe-course-2026.1";
    private static final List<String> LEGACY_BODY_KEYS = List.of(
            "course_purpose", "model_principles", "analysis_process", "course_summary");
    private static final String FORMAL_STRUCTURE = """
            [{"key":"cover","title":"封面","required":true,"editable":false,"maxLevel":1},
             {"key":"report_summary","title":"报告摘要","required":true,"editable":false,"maxLevel":1,
              "children":[
                {"key":"summary_methods","title":"主要模型方法","required":true,"editable":true,"maxLevel":1},
                {"key":"summary_best_performance","title":"模型的最佳性能","required":true,"editable":true,"maxLevel":1},
                {"key":"summary_word_count","title":"报告总字数","required":true,"editable":true,"maxLevel":1},
                {"key":"summary_code_lines","title":"代码行数","required":true,"editable":true,"maxLevel":1}]},
             {"key":"body","title":"报告正文","required":true,"editable":false,"maxLevel":1,
              "children":[
                {"key":"report_body","title":"报告正文（标题与内容由学生自行确定）",
                 "required":true,"editable":true,"maxLevel":3}]},
             {"key":"references","title":"参考文献","required":false,"editable":false,"maxLevel":1}]
            """.replaceAll("\\s+", " ").trim();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        updateFormalTemplateStructures(connection);
        for (long paperId : legacyPaperIds(connection)) {
            migratePaper(connection, paperId);
        }
    }

    private void updateFormalTemplateStructures(Connection connection) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE tm_template_version
                SET structure_json = ?
                WHERE version_no = ?
                  AND template_id IN (
                    SELECT id FROM tm_template WHERE paper_type = 'course'
                  )
                """)) {
            statement.setString(1, FORMAL_STRUCTURE);
            statement.setString(2, FORMAL_VERSION);
            statement.executeUpdate();
        }
    }

    private List<Long> legacyPaperIds(Connection connection) throws Exception {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT p.id
                FROM paper_paper p
                JOIN tm_template_version v ON v.id = p.template_version_id
                JOIN tm_template t ON t.id = v.template_id
                WHERE t.paper_type = 'course'
                  AND v.version_no = ?
                  AND EXISTS (
                    SELECT 1 FROM paper_chapter c
                    WHERE c.paper_id = p.id
                      AND c.section_key IN ('course_purpose','model_principles',
                                            'analysis_process','course_summary')
                  )
                  AND NOT EXISTS (
                    SELECT 1 FROM paper_chapter c
                    WHERE c.paper_id = p.id AND c.section_key = 'report_body'
                  )
                ORDER BY p.id
                """)) {
            statement.setString(1, FORMAL_VERSION);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) ids.add(rows.getLong(1));
            }
        }
        return ids;
    }

    private void migratePaper(Connection connection, long paperId) throws Exception {
        Long bodyContainerId = bodyContainerId(connection, paperId);
        List<LegacyChapter> chapters = legacyChapters(connection, paperId);
        if (bodyContainerId == null || chapters.isEmpty()) return;

        ObjectNode merged = objectMapper.createObjectNode();
        merged.put("type", "doc");
        ArrayNode content = merged.putArray("content");
        for (LegacyChapter chapter : chapters) {
            content.add(heading(chapter.title()));
            JsonNode oldDocument = parseDocument(chapter.contentJson(), chapter.legacyContent());
            oldDocument.path("content").forEach(content::add);
        }

        long reportBodyId = insertReportBody(
                connection, paperId, bodyContainerId, chapters.get(0).sortOrder(),
                merged.toString(), plainText(merged));
        rebuildCitations(connection, paperId, reportBodyId, merged);
        for (LegacyChapter chapter : chapters) {
            repointDependencies(connection, paperId, chapter.id(), reportBodyId);
        }
        deleteLegacyChapters(connection, chapters);
    }

    private Long bodyContainerId(Connection connection, long paperId) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id FROM paper_chapter
                WHERE paper_id = ? AND section_key = 'body'
                ORDER BY sort_order LIMIT 1
                """)) {
            statement.setLong(1, paperId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getLong(1) : null;
            }
        }
    }

    private List<LegacyChapter> legacyChapters(Connection connection, long paperId) throws Exception {
        List<LegacyChapter> result = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, sort_order, title, content, content_json
                FROM paper_chapter
                WHERE paper_id = ?
                  AND section_key IN ('course_purpose','model_principles',
                                      'analysis_process','course_summary')
                ORDER BY sort_order, id
                """)) {
            statement.setLong(1, paperId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new LegacyChapter(
                            rows.getLong("id"),
                            rows.getInt("sort_order"),
                            rows.getString("title"),
                            rows.getString("content"),
                            rows.getString("content_json")));
                }
            }
        }
        return result;
    }

    private long insertReportBody(
            Connection connection,
            long paperId,
            long parentId,
            int sortOrder,
            String contentJson,
            String content) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO paper_chapter
                    (paper_id, parent_id, level_no, sort_order, title, content, content_json,
                     required_flag, editable_flag, lock_version, section_key)
                VALUES (?, ?, 2, ?, ?, ?, ?, TRUE, TRUE, 0, 'report_body')
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, paperId);
            statement.setLong(2, parentId);
            statement.setInt(3, sortOrder);
            statement.setString(4, "报告正文（标题与内容由学生自行确定）");
            statement.setString(5, content);
            statement.setString(6, contentJson);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new IllegalStateException("Could not create report_body chapter");
                return keys.getLong(1);
            }
        }
    }

    private void repointDependencies(
            Connection connection,
            long paperId,
            long oldChapterId,
            long reportBodyId) throws Exception {
        updateChapterReference(connection,
                "UPDATE res_resource SET chapter_id = ? WHERE chapter_id = ?",
                reportBodyId, oldChapterId);
        updateChapterReference(connection,
                "UPDATE rev_review SET chapter_id = ? WHERE chapter_id = ?",
                reportBodyId, oldChapterId);
        // Annotation chapter IDs refer to immutable submitted snapshots. Keep the legacy
        // IDs so historical selections and ranges continue to resolve against those snapshots.
    }

    private void rebuildCitations(
            Connection connection,
            long paperId,
            long reportBodyId,
            JsonNode mergedDocument) throws Exception {
        List<CitationOccurrence> occurrences = new ArrayList<>();
        collectCitationOccurrences(mergedDocument, "", occurrences);
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO ref_citation (paper_id, reference_id, chapter_id, anchor_pos)
                SELECT ?, r.id, ?, ?
                FROM ref_reference r
                WHERE r.id = ? AND r.paper_id = ?
                """)) {
            for (CitationOccurrence occurrence : occurrences) {
                statement.setLong(1, paperId);
                statement.setLong(2, reportBodyId);
                statement.setString(3, occurrence.anchorPosition());
                statement.setLong(4, occurrence.referenceId());
                statement.setLong(5, paperId);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private void collectCitationOccurrences(
            JsonNode node,
            String path,
            List<CitationOccurrence> result) {
        if ("citation".equals(node.path("type").asText())) {
            result.add(new CitationOccurrence(
                    node.path("attrs").path("referenceId").asLong(), path));
        }
        JsonNode children = node.get("content");
        if (children == null || !children.isArray()) return;
        for (int index = 0; index < children.size(); index++) {
            String childPath = path.isEmpty()
                    ? "content[" + index + "]"
                    : path + ".content[" + index + "]";
            collectCitationOccurrences(children.get(index), childPath, result);
        }
    }

    private void updateChapterReference(
            Connection connection,
            String sql,
            long reportBodyId,
            long oldChapterId) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reportBodyId);
            statement.setLong(2, oldChapterId);
            statement.executeUpdate();
        }
    }

    private void deleteLegacyChapters(Connection connection, List<LegacyChapter> chapters) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM paper_chapter WHERE id = ?")) {
            for (LegacyChapter chapter : chapters) {
                statement.setLong(1, chapter.id());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private JsonNode parseDocument(String contentJson, String legacyContent) {
        try {
            JsonNode parsed = contentJson == null ? null : objectMapper.readTree(contentJson);
            if (parsed != null && "doc".equals(parsed.path("type").asText())
                    && parsed.path("content").isArray()) {
                return parsed;
            }
        } catch (Exception ignored) {
            // Preserve the legacy plain text below.
        }
        ObjectNode document = objectMapper.createObjectNode();
        document.put("type", "doc");
        ArrayNode content = document.putArray("content");
        ObjectNode paragraph = content.addObject();
        paragraph.put("type", "paragraph");
        ArrayNode inline = paragraph.putArray("content");
        if (legacyContent != null && !legacyContent.isBlank()) {
            inline.addObject().put("type", "text").put("text", legacyContent);
        }
        return document;
    }

    private ObjectNode heading(String title) {
        ObjectNode heading = objectMapper.createObjectNode();
        heading.put("type", "heading");
        heading.putObject("attrs").put("level", 1);
        ArrayNode inline = heading.putArray("content");
        inline.addObject().put("type", "text").put("text", title == null ? "" : title);
        return heading;
    }

    private String plainText(JsonNode node) {
        StringBuilder value = new StringBuilder();
        appendText(node, value);
        return value.toString().trim();
    }

    private void appendText(JsonNode node, StringBuilder value) {
        if ("text".equals(node.path("type").asText())) {
            value.append(node.path("text").asText());
            return;
        }
        JsonNode children = node.get("content");
        if (children == null || !children.isArray()) return;
        for (JsonNode child : children) {
            int before = value.length();
            appendText(child, value);
            if (value.length() > before
                    && !"text".equals(child.path("type").asText())
                    && !value.toString().endsWith("\n")) {
                value.append('\n');
            }
        }
    }

    private record LegacyChapter(
            long id,
            int sortOrder,
            String title,
            String legacyContent,
            String contentJson) {
    }

    private record CitationOccurrence(long referenceId, String anchorPosition) {
    }
}

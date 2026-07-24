package com.papergen.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaRichDocumentMigrationTest {

    @Test
    void v4AddsRichContentEditabilityAndExactAnnotationAnchorsWithoutLosingLegacyContent() throws Exception {
        String databaseName = "rich_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + databaseName
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

        migrateTo(url, "3");
        insertLegacyChapterAndAnnotation(url);
        migrateTo(url, "4");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(columns(connection, "paper_chapter"))
                    .contains("content_json", "editable_flag", "content", "lock_version");
            assertThat(columns(connection, "annotation"))
                    .contains("selected_text", "anchor_json", "range_start", "range_end");
            assertThat(scalarString(connection,
                    "SELECT content FROM paper_chapter WHERE id = 1"))
                    .isEqualTo("legacy chapter text");
            assertThat(scalarBoolean(connection,
                    "SELECT editable_flag FROM paper_chapter WHERE id = 1"))
                    .isTrue();
            assertThat(scalarString(connection,
                    "SELECT content_json FROM paper_chapter WHERE id = 1"))
                    .isNull();
        }
    }

    private static void migrateTo(String url, String version) {
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target(version)
                .load()
                .migrate();
    }

    private static void insertLegacyChapterAndAnnotation(String url) throws Exception {
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO sys_college (id, name, code) VALUES (1, 'College', 'C1')");
            statement.executeUpdate("INSERT INTO sys_user (id, username, password_hash, name, role, college_id) "
                    + "VALUES (1, 'student', 'hash', 'Student', 'student', 1), "
                    + "(2, 'teacher', 'hash', 'Teacher', 'teacher', 1)");
            statement.executeUpdate("INSERT INTO tm_template "
                    + "(id, name, college_id, paper_type, current_version) "
                    + "VALUES (1, 'Template', 1, 'course', '1')");
            statement.executeUpdate("INSERT INTO tm_template_version "
                    + "(id, template_id, version_no, structure_json, format_json, published_at, published_by) "
                    + "VALUES (1, 1, '1', '{}', '{}', CURRENT_TIMESTAMP, 2)");
            statement.executeUpdate("INSERT INTO paper_paper "
                    + "(id, title, student_id, teacher_id, template_version_id, status) "
                    + "VALUES (1, 'Paper', 1, 2, 1, 'draft')");
            statement.executeUpdate("INSERT INTO paper_chapter "
                    + "(id, paper_id, level_no, sort_order, title, content, required_flag) "
                    + "VALUES (1, 1, 1, 1, 'Chapter', 'legacy chapter text', TRUE)");
            statement.executeUpdate("INSERT INTO annotation "
                    + "(id, paper_id, chapter_id, range_start, range_end, content, creator_id) "
                    + "VALUES (1, 1, '1', 0, 6, 'Please revise', 2)");
        }
    }

    private static Set<String> columns(Connection connection, String table) throws Exception {
        Set<String> columns = new HashSet<>();
        try (ResultSet resultSet = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, table, "%")) {
            while (resultSet.next()) {
                columns.add(resultSet.getString("COLUMN_NAME").toLowerCase());
            }
        }
        return columns;
    }

    private static String scalarString(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private static boolean scalarBoolean(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getBoolean(1);
        }
    }
}

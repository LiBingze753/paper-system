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

class SchemaGraduationThesisMigrationTest {
    @Test
    void v5AddsFormalThesisMetadataSemanticSectionsAndTypedReferences() throws Exception {
        String url = "jdbc:h2:mem:thesis_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        migrate(url, "4");
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO sys_college (id,name,code) VALUES (1,'College','C1')");
            statement.executeUpdate("INSERT INTO tm_template (id,name,college_id,paper_type,current_version) "
                    + "VALUES (1,'Legacy graduation template',1,'graduation','1.0.0')");
            statement.executeUpdate("INSERT INTO tm_template_version "
                    + "(id,template_id,version_no,structure_json,format_json,published_at) "
                    + "VALUES (1,1,'1.0.0','[]','{}',CURRENT_TIMESTAMP)");
        }
        migrate(url, "5");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(columns(connection, "paper_paper")).contains(
                    "title_en", "major_name", "student_number", "grade_name",
                    "work_type", "completion_year", "completion_month");
            assertThat(columns(connection, "paper_chapter")).contains("section_key");
            assertThat(columns(connection, "ref_reference")).contains(
                    "reference_type", "publisher", "publication_place", "url", "accessed_date");
            assertThat(value(connection, "SELECT current_version FROM tm_template WHERE id=1"))
                    .isEqualTo("swufe-2026.1");
            assertThat(value(connection, "SELECT structure_json FROM tm_template_version "
                    + "WHERE template_id=1 AND version_no='swufe-2026.1'"))
                    .contains("toc", "acknowledgements", "back_cover");
        }
    }

    @Test
    void v6AddsCourseMetadataAndPublishesOnlyTheFormalCourseTemplate() throws Exception {
        String url = "jdbc:h2:mem:course_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        migrate(url, "5");
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO sys_college (id,name,code) VALUES (1,'College','C1')");
            statement.executeUpdate("INSERT INTO tm_template (id,name,college_id,paper_type,current_version) "
                    + "VALUES (1,'西南财经大学课程论文模板',1,'course','2.0.0'),"
                    + "(2,'Graduation',1,'graduation','swufe-2026.1'),"
                    + "(3,'Custom enabled course template',1,'course','7.4.2'),"
                    + "(4,'西南财经大学课程论文模板',1,'course','3.0.0')");
            statement.executeUpdate("INSERT INTO tm_template_version "
                    + "(id,template_id,version_no,structure_json,format_json,published_at) VALUES "
                    + "(1,1,'2.0.0','[]','{}',CURRENT_TIMESTAMP),"
                    + "(2,2,'swufe-2026.1','[]','{}',CURRENT_TIMESTAMP),"
                    + "(3,3,'7.4.2','[{\"key\":\"custom\"}]','{\"custom\":true}',CURRENT_TIMESTAMP),"
                    + "(4,4,'3.0.0','[{\"key\":\"disabled\"}]','{\"disabled\":true}',CURRENT_TIMESTAMP)");
            statement.executeUpdate("UPDATE tm_template SET status='disabled' WHERE id=4");
        }
        migrate(url, "6");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(columns(connection, "paper_paper")).contains("course_name", "academic_year", "semester");
            assertThat(columnSize(connection, "paper_paper", "course_name")).isEqualTo(200);
            assertThat(columnSize(connection, "paper_paper", "academic_year")).isEqualTo(32);
            assertThat(columnSize(connection, "paper_paper", "semester")).isEqualTo(16);
            assertThat(value(connection, "SELECT current_version FROM tm_template WHERE id=1"))
                    .isEqualTo("swufe-course-2026.1");
            assertThat(value(connection, "SELECT current_version FROM tm_template WHERE id=2"))
                    .isEqualTo("swufe-2026.1");
            assertThat(value(connection, "SELECT current_version FROM tm_template WHERE id=3"))
                    .isEqualTo("7.4.2");
            assertThat(value(connection, "SELECT COUNT(*) FROM tm_template_version "
                    + "WHERE template_id=3 AND version_no='swufe-course-2026.1'"))
                    .isEqualTo("0");
            assertThat(value(connection, "SELECT structure_json FROM tm_template_version "
                    + "WHERE template_id=3 AND version_no='7.4.2'"))
                    .contains("custom");
            assertThat(value(connection, "SELECT current_version FROM tm_template WHERE id=4"))
                    .isEqualTo("3.0.0");
            assertThat(value(connection, "SELECT COUNT(*) FROM tm_template_version "
                    + "WHERE template_id=4 AND version_no='swufe-course-2026.1'"))
                    .isEqualTo("0");
            assertThat(value(connection, "SELECT structure_json FROM tm_template_version "
                    + "WHERE template_id=4 AND version_no='3.0.0'"))
                    .contains("disabled");
            assertThat(value(connection, "SELECT structure_json FROM tm_template_version "
                    + "WHERE template_id=1 AND version_no='swufe-course-2026.1'"))
                    .contains("report_summary", "summary_methods", "summary_best_performance", "summary_word_count",
                            "summary_code_lines", "course_purpose", "model_principles", "analysis_process", "course_summary");
            assertThat(value(connection, "SELECT format_json FROM tm_template_version "
                    + "WHERE template_id=1 AND version_no='swufe-course-2026.1'"))
                    .contains("\\\"topMm\\\":20", "\\\"bottomMm\\\":4.3", "\\\"leftMm\\\":31.7", "\\\"rightMm\\\":31.7",
                            "\\\"header\\\":{\\\"enabled\\\":false", "\\\"footer\\\":{\\\"enabled\\\":false");
        }
    }

    private static void migrate(String url, String target) {
        Flyway.configure().dataSource(url, "sa", "").locations("classpath:db/migration")
                .target(target).load().migrate();
    }

    private static Set<String> columns(Connection connection, String table) throws Exception {
        Set<String> columns = new HashSet<>();
        try (ResultSet resultSet = connection.getMetaData().getColumns(connection.getCatalog(), null, table, "%")) {
            while (resultSet.next()) columns.add(resultSet.getString("COLUMN_NAME").toLowerCase());
        }
        return columns;
    }

    private static String value(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private static int columnSize(Connection connection, String table, String column) throws Exception {
        try (ResultSet resultSet = connection.getMetaData().getColumns(connection.getCatalog(), null, table, column)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt("COLUMN_SIZE");
        }
    }
}

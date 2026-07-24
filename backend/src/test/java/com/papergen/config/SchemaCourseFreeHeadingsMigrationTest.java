package com.papergen.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaCourseFreeHeadingsMigrationTest {
    @Test
    void v7ConsolidatesLegacyCourseTopicsIntoOneStudentControlledBody() throws Exception {
        String url = "jdbc:h2:mem:course_body_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        migrate(url, "6");
        insertLegacyCoursePaper(url);

        migrate(url, "7");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            String structure = value(connection,
                    "SELECT structure_json FROM tm_template_version WHERE id=10");
            assertThat(structure)
                    .contains("report_body", "maxLevel", ":3")
                    .doesNotContain("course_purpose", "model_principles",
                            "analysis_process", "course_summary");

            assertThat(value(connection,
                    "SELECT COUNT(*) FROM paper_chapter WHERE paper_id=100 AND section_key='report_body'"))
                    .isEqualTo("1");
            assertThat(value(connection,
                    "SELECT COUNT(*) FROM paper_chapter WHERE paper_id=100 AND section_key IN "
                            + "('course_purpose','model_principles','analysis_process','course_summary')"))
                    .isEqualTo("0");

            String body = value(connection,
                    "SELECT content_json FROM paper_chapter WHERE paper_id=100 AND section_key='report_body'");
            assertInOrder(body,
                    "一、学生原有主题", "原有第一部分正文",
                    "二、学生原有方法", "原有第二部分正文",
                    "三、学生原有分析", "原有第三部分正文",
                    "四、学生原有结论", "原有第四部分正文");
            assertThat(body).contains(
                    "\"type\":\"heading\"", "\"level\":1",
                    "\"resourceId\":41");

            long reportBodyId = Long.parseLong(value(connection,
                    "SELECT id FROM paper_chapter WHERE paper_id=100 AND section_key='report_body'"));
            assertThat(value(connection, "SELECT chapter_id FROM res_resource WHERE id=41"))
                    .isEqualTo(String.valueOf(reportBodyId));
            assertThat(value(connection,
                    "SELECT chapter_id FROM ref_citation WHERE reference_id=50"))
                    .isEqualTo(String.valueOf(reportBodyId));
            assertThat(value(connection,
                    "SELECT anchor_pos FROM ref_citation WHERE reference_id=50"))
                    .isEqualTo("content[4].content[1]");

            // Submitted snapshots are immutable. Their annotations must keep the embedded legacy
            // chapter ID instead of being rebound to the current editable report_body.
            assertThat(value(connection, "SELECT chapter_id FROM annotation WHERE id=70"))
                    .isEqualTo("21");
            assertThat(value(connection, "SELECT content_json FROM sub_snapshot WHERE id=60"))
                    .contains("\"id\":21", "原有第一部分正文");
            assertThat(value(connection, "SELECT chapter_id FROM rev_review WHERE id=80"))
                    .isEqualTo(String.valueOf(reportBodyId));
        }

        migrate(url, "7");
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(value(connection,
                    "SELECT COUNT(*) FROM paper_chapter WHERE paper_id=100 AND section_key='report_body'"))
                    .isEqualTo("1");
            assertThat(occurrences(value(connection,
                    "SELECT content_json FROM paper_chapter WHERE paper_id=100 AND section_key='report_body'"),
                    "一、学生原有主题")).isEqualTo(1);
        }
    }

    private static void insertLegacyCoursePaper(String url) throws Exception {
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO sys_college (id,name,code) VALUES (1,'College','C1')");
            statement.executeUpdate("INSERT INTO sys_user "
                    + "(id,username,password_hash,name,role,college_id) "
                    + "VALUES (1,'student','hash','Student','student',1)");
            statement.executeUpdate("INSERT INTO tm_template "
                    + "(id,name,college_id,paper_type,current_version) "
                    + "VALUES (10,'Formal course',1,'course','swufe-course-2026.1')");
            statement.executeUpdate("INSERT INTO tm_template_version "
                    + "(id,template_id,version_no,structure_json,format_json,published_at) VALUES "
                    + "(10,10,'swufe-course-2026.1',"
                    + "'[{\"key\":\"body\",\"title\":\"报告正文\",\"required\":true,\"editable\":false,"
                    + "\"children\":[{\"key\":\"course_purpose\",\"title\":\"一、课程设计目的介绍\","
                    + "\"required\":true,\"editable\":true}]}]','{}',CURRENT_TIMESTAMP)");
            statement.executeUpdate("INSERT INTO paper_paper "
                    + "(id,title,student_id,template_version_id,status) "
                    + "VALUES (100,'Existing course paper',1,10,'draft')");
            statement.executeUpdate("INSERT INTO paper_chapter "
                    + "(id,paper_id,parent_id,level_no,sort_order,title,content,content_json,"
                    + "required_flag,editable_flag,section_key) VALUES "
                    + "(20,100,NULL,1,20,'报告正文','',"
                    + "'{\"type\":\"doc\",\"content\":[]}',TRUE,FALSE,'body'),"
                    + "(21,100,20,2,21,'一、学生原有主题','原有第一部分正文',"
                    + "'{\"type\":\"doc\",\"content\":["
                    + "{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"原有第一部分正文\"}]},"
                    + "{\"type\":\"image\",\"attrs\":{\"resourceId\":41,\"caption\":\"原图\"}}]}',"
                    + "TRUE,TRUE,'course_purpose'),"
                    + "(22,100,20,2,22,'二、学生原有方法','原有第二部分正文',"
                    + "'{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":["
                    + "{\"type\":\"text\",\"text\":\"原有第二部分正文\"},"
                    + "{\"type\":\"citation\",\"attrs\":{\"referenceId\":50}}]}]}',"
                    + "TRUE,TRUE,'model_principles'),"
                    + "(23,100,20,2,23,'三、学生原有分析','原有第三部分正文',"
                    + "'{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":["
                    + "{\"type\":\"text\",\"text\":\"原有第三部分正文\"}]}]}',"
                    + "TRUE,TRUE,'analysis_process'),"
                    + "(24,100,20,2,24,'四、学生原有结论','原有第四部分正文',"
                    + "'{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":["
                    + "{\"type\":\"text\",\"text\":\"原有第四部分正文\"}]}]}',"
                    + "TRUE,TRUE,'course_summary')");
            statement.executeUpdate("INSERT INTO res_resource "
                    + "(id,paper_id,chapter_id,resource_type,storage_key) "
                    + "VALUES (41,100,21,'image','legacy-course-image.png')");
            statement.executeUpdate("INSERT INTO ref_reference "
                    + "(id,paper_id,order_no,authors,title,source,publication_year) "
                    + "VALUES (50,100,1,'Author','Referenced work','Journal',2026)");
            statement.executeUpdate("INSERT INTO ref_citation "
                    + "(id,paper_id,reference_id,chapter_id,anchor_pos) "
                    + "VALUES (51,100,50,22,'content[0].content[1]')");
            statement.executeUpdate("INSERT INTO sub_snapshot "
                    + "(id,paper_id,content_json,version_seq,operator_id) VALUES "
                    + "(60,100,'{\"paper\":{\"id\":100},\"chapters\":["
                    + "{\"id\":21,\"content\":\"原有第一部分正文\"}]}',1,1)");
            statement.executeUpdate("INSERT INTO annotation "
                    + "(id,paper_id,chapter_id,range_start,range_end,content,creator_id,snapshot_version) "
                    + "VALUES (70,100,'21',0,4,'历史批注',1,1)");
            statement.executeUpdate("INSERT INTO rev_review "
                    + "(id,snapshot_id,chapter_id,review_result) "
                    + "VALUES (80,60,21,'RETURN')");
        }
    }

    private static void migrate(String url, String target) {
        Flyway.configure().dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target(target).load().migrate();
    }

    private static String value(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private static void assertInOrder(String value, String... parts) {
        int previous = -1;
        for (String part : parts) {
            int next = value.indexOf(part, previous + 1);
            assertThat(next).as("position of %s", part).isGreaterThan(previous);
            previous = next;
        }
    }

    private static int occurrences(String value, String token) {
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(token, offset)) >= 0) {
            count++;
            offset += token.length();
        }
        return count;
    }
}

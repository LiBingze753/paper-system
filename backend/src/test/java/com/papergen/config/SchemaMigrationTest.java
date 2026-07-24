package com.papergen.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:schema_baseline;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.jwt.secret=test-only-jwt-secret-key-with-at-least-32-bytes"
})
class SchemaMigrationTest {
    @Autowired
    DataSource dataSource;

    @Test
    void flywayCreatesCanonicalTeamSchema() throws Exception {
        Set<String> tables = tables();
        assertThat(tables).contains(
                "sys_college", "sys_user", "tm_template", "tm_template_version",
                "paper_paper", "paper_chapter", "res_resource", "ref_reference",
                "ref_citation", "sub_snapshot", "review_record", "annotation",
                "paper_status_log", "exp_export_task", "audit_log");
        assertThat(tables).doesNotContain("sub_submission_snapshot");
    }

    @Test
    void repairedPaperAndSnapshotColumnsExist() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(columns(connection, "paper_paper"))
                    .contains("template_version_id", "lock_version", "is_locked", "current_snapshot_id")
                    .doesNotContain("template_id", "version");
            assertThat(columns(connection, "sub_snapshot"))
                    .contains("paper_id", "version_seq", "content_json", "snapshot_type",
                            "operator_id", "operator_role", "submit_time", "is_current");
        }
    }

    @Test
    void nullableOwnershipReferencesPreserveUsersAndPapersOnDelete() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertDeleteRule(connection, "sys_user", "college_id", DatabaseMetaData.importedKeySetNull);
            assertDeleteRule(connection, "paper_paper", "teacher_id", DatabaseMetaData.importedKeySetNull);
        }
    }

    @Test
    void paperConcurrencyAndChapterContractColumnsExist() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(columns(connection, "paper_paper"))
                    .contains("lock_version", "template_version_id", "submitted_at");
            assertThat(columns(connection, "paper_chapter"))
                    .contains("level_no", "sort_order", "required_flag", "lock_version");
            assertThat(columns(connection, "res_resource"))
                    .contains("original_name", "mime_type", "size_bytes", "storage_key");
        }
    }

    private Set<String> tables() throws Exception {
        Set<String> tables = new HashSet<>();
        try (Connection connection = dataSource.getConnection();
             ResultSet resultSet = connection.getMetaData()
                     .getTables(connection.getCatalog(), connection.getSchema(), "%", new String[]{"TABLE"})) {
            while (resultSet.next()) {
                tables.add(resultSet.getString("TABLE_NAME").toLowerCase());
            }
        }
        tables.remove("flyway_schema_history");
        return tables;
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

    private static void assertDeleteRule(Connection connection,
                                         String table,
                                         String column,
                                         int expectedRule) throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getImportedKeys(connection.getCatalog(), null, table)) {
            while (resultSet.next()) {
                if (column.equalsIgnoreCase(resultSet.getString("FKCOLUMN_NAME"))) {
                    assertThat(resultSet.getShort("DELETE_RULE")).isEqualTo((short) expectedRule);
                    return;
                }
            }
        }
        throw new AssertionError("Missing foreign key for " + table + "." + column);
    }
}

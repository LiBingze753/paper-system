package com.papergen.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaUpgradeMigrationTest {

    @Test
    void reviewSnapshotRemapReferencesTemporaryTableOnlyOnce() throws Exception {
        String migration;
        try (var stream = getClass().getResourceAsStream(
                "/db/migration/V2__repair_integration_contract.sql")) {
            assertThat(stream).isNotNull();
            migration = new String(stream.readAllBytes(), StandardCharsets.UTF_8)
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("\\s+", " ");
        }

        int remapStart = migration.indexOf("update review_record review");
        String remapStatement = migration.substring(
                remapStart,
                migration.indexOf("update sub_snapshot", remapStart));

        assertThat(remapStatement)
                .contains("update review_record review set snapshot_id = coalesce((")
                .contains("), review.snapshot_id)")
                .doesNotContain("where exists");
        assertThat(occurrences(remapStatement, "tmp_snapshot_merge_map")).isEqualTo(1);
    }

    @Test
    void v2SafelyReconcilesLegacySnapshotsStatusesAndCurrentPointers() throws Exception {
        String databaseName = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + databaseName
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

        migrateTo(url, "1");
        insertV1Fixture(url);
        migrateTo(url, "2");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            long paperOneV2 = scalarLong(connection,
                    "SELECT id FROM sub_snapshot WHERE paper_id = 100 AND version_seq = 2");
            long paperOneV3 = scalarLong(connection,
                    "SELECT id FROM sub_snapshot WHERE paper_id = 100 AND version_seq = 3");
            long paperTwoV2 = scalarLong(connection,
                    "SELECT id FROM sub_snapshot WHERE paper_id = 200 AND version_seq = 2");

            assertThat(paperOneV2).isEqualTo(20L);
            assertThat(paperTwoV2).isNotEqualTo(1L);
            assertThat(scalarLong(connection,
                    "SELECT snapshot_id FROM review_record WHERE id = 501")).isEqualTo(paperOneV2);
            assertThat(scalarLong(connection,
                    "SELECT snapshot_id FROM review_record WHERE id = 502")).isEqualTo(paperTwoV2);
            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM review_record r LEFT JOIN sub_snapshot s ON s.id = r.snapshot_id "
                            + "WHERE s.id IS NULL")).isZero();

            assertThat(scalarString(connection,
                    "SELECT status FROM paper_paper WHERE id = 100")).isEqualTo("completed");
            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM review_record WHERE from_status = 'approved' OR to_status = 'approved'"))
                    .isZero();
            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM paper_status_log WHERE status = 'approved' "
                            + "OR from_status = 'approved' OR to_status = 'approved'"))
                    .isZero();

            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM sub_snapshot WHERE paper_id = 100 AND is_current = TRUE"))
                    .isEqualTo(1L);
            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM sub_snapshot WHERE paper_id = 200 AND is_current = TRUE"))
                    .isEqualTo(1L);
            assertThat(scalarLong(connection,
                    "SELECT current_snapshot_id FROM paper_paper WHERE id = 100")).isEqualTo(paperOneV3);
            assertThat(scalarLong(connection,
                    "SELECT current_snapshot_id FROM paper_paper WHERE id = 200")).isEqualTo(paperTwoV2);
            assertThat(scalarLong(connection,
                    "SELECT COUNT(*) FROM sub_snapshot WHERE operator_id IS NULL")).isZero();

            assertThat(columnNullable(connection, "sub_snapshot", "operator_id"))
                    .isEqualTo(DatabaseMetaData.columnNoNulls);
            assertThat(hasForeignKey(connection, "review_record", "snapshot_id", "sub_snapshot"))
                    .isTrue();
            assertThat(hasForeignKey(connection, "paper_paper", "current_snapshot_id", "sub_snapshot"))
                    .isTrue();
            assertThat(tableExists(connection, "sub_submission_snapshot")).isFalse();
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

    private static void insertV1Fixture(String url) throws Exception {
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
                    + "(id, title, student_id, teacher_id, template_version_id, status) VALUES "
                    + "(100, 'Paper One', 1, 2, 1, 'approved'), "
                    + "(200, 'Paper Two', 1, 2, 1, 'returned')");

            statement.executeUpdate("INSERT INTO sub_snapshot "
                    + "(id, paper_id, snapshot_json, version_seq, teacher_id) VALUES "
                    + "(1, 100, '{\"source\":\"canonical-v1\"}', 1, 2), "
                    + "(2, 200, '{\"source\":\"canonical-v1\"}', 1, 2), "
                    + "(20, 100, '{\"source\":\"canonical-v2\"}', 2, 2)");
            statement.executeUpdate("INSERT INTO sub_submission_snapshot "
                    + "(id, paper_id, version_seq, content_json, snapshot_type, operator_id, "
                    + "operator_role, is_current) VALUES "
                    + "(1, 200, 2, '{\"source\":\"legacy-overlap\"}', 'student_submit', 1, 'student', TRUE), "
                    + "(7, 100, 2, '{\"source\":\"legacy-duplicate-version\"}', 'student_submit', 1, 'student', TRUE), "
                    + "(8, 100, 3, '{\"source\":\"legacy-latest\"}', 'student_submit', 1, 'student', TRUE)");

            statement.executeUpdate("INSERT INTO review_record "
                    + "(id, paper_id, snapshot_id, teacher_id, action, from_status, to_status) VALUES "
                    + "(501, 100, 7, 2, 'PASS', 'submitted', 'approved'), "
                    + "(502, 200, 1, 2, 'RETURN', 'approved', 'returned')");
            statement.executeUpdate("INSERT INTO paper_status_log "
                    + "(id, paper_id, status, operator_id, operator_role, from_status, to_status) VALUES "
                    + "(601, 100, 'approved', 2, 'teacher', 'submitted', 'approved')");
        }
    }

    private static long scalarLong(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getLong(1);
        }
    }

    private static String scalarString(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString(1);
        }
    }

    private static int columnNullable(Connection connection, String table, String column) throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getColumns(connection.getCatalog(), null, table, column)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getInt("NULLABLE");
        }
    }

    private static boolean hasForeignKey(Connection connection,
                                         String table,
                                         String column,
                                         String referencedTable) throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getImportedKeys(connection.getCatalog(), null, table)) {
            while (resultSet.next()) {
                if (column.equalsIgnoreCase(resultSet.getString("FKCOLUMN_NAME"))
                        && referencedTable.equalsIgnoreCase(resultSet.getString("PKTABLE_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean tableExists(Connection connection, String table) throws Exception {
        try (ResultSet resultSet = connection.getMetaData()
                .getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            return resultSet.next();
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

package com.papergen.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaDriftNormalizationTest {

    @Test
    void normalizesEmptyHibernateManagedV1BeforeFlywayUpgrade() throws Exception {
        String databaseName = "drift_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + databaseName
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

        migrateTo(url, "1");
        simulateServerDrift(url);
        executeMaintenanceSql(url, "/db/maintenance/normalize_empty_v1_hibernate_drift.sql");
        migrateTo(url, "4");

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(flywayVersion(connection)).isEqualTo("4");
            assertThat(tableExists(connection, "submission_snapshot")).isFalse();
            assertThat(tableExists(connection, "sub_submission_snapshot")).isFalse();
            assertThat(columnExists(connection, "paper_paper", "is_locked")).isTrue();
            assertThat(columnExists(connection, "paper_paper", "current_snapshot_id")).isTrue();
            assertThat(columnExists(connection, "paper_paper", "template_id")).isFalse();
            assertThat(columnExists(connection, "paper_paper", "version")).isFalse();
            assertThat(columnExists(connection, "paper_chapter", "lock_version")).isTrue();
            assertThat(columnExists(connection, "paper_chapter", "content_json")).isTrue();
            assertThat(constraintExists(connection, "paper_status_log_chk_1")).isFalse();
            assertThat(constraintExists(connection, "paper_status_log_chk_2")).isFalse();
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

    private static void simulateServerDrift(String url) throws Exception {
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE paper_paper ADD COLUMN is_locked BOOLEAN NOT NULL DEFAULT FALSE");
            statement.executeUpdate("ALTER TABLE paper_paper ADD COLUMN current_snapshot_id BIGINT NULL");
            statement.executeUpdate("ALTER TABLE paper_paper ADD COLUMN template_id BIGINT NOT NULL");
            statement.executeUpdate("ALTER TABLE paper_paper ADD COLUMN version BIGINT NOT NULL");
            statement.executeUpdate("DROP TABLE sub_submission_snapshot");
            statement.executeUpdate("CREATE TABLE submission_snapshot ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, paper_id BIGINT NOT NULL, "
                    + "version INT NOT NULL, content_json JSON NOT NULL, snapshot_type VARCHAR(32) NOT NULL, "
                    + "operator_id BIGINT NOT NULL, operator_role VARCHAR(32) NOT NULL, "
                    + "submit_time TIMESTAMP(6) NOT NULL, is_current BOOLEAN NOT NULL)");
            statement.executeUpdate("ALTER TABLE paper_status_log ALTER COLUMN from_status INT");
            statement.executeUpdate("ALTER TABLE paper_status_log ALTER COLUMN to_status INT");
            statement.executeUpdate("ALTER TABLE paper_status_log ADD CONSTRAINT paper_status_log_chk_1 "
                    + "CHECK (from_status BETWEEN 0 AND 6)");
            statement.executeUpdate("ALTER TABLE paper_status_log ADD CONSTRAINT paper_status_log_chk_2 "
                    + "CHECK (to_status BETWEEN 0 AND 6)");
        }
    }

    private static void executeMaintenanceSql(String url, String resource) throws Exception {
        String sql;
        try (var stream = SchemaDriftNormalizationTest.class.getResourceAsStream(resource)) {
            assertThat(stream).as("maintenance SQL %s", resource).isNotNull();
            sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            for (String command : sql.split(";")) {
                if (!command.isBlank()) {
                    String h2Compatible = command.trim().replace(" DROP CHECK ", " DROP CONSTRAINT ");
                    statement.execute(h2Compatible);
                }
            }
        }
    }

    private static String flywayVersion(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT version FROM flyway_schema_history WHERE success = TRUE ORDER BY installed_rank DESC")) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }

    private static boolean tableExists(Connection connection, String table) throws Exception {
        try (ResultSet result = connection.getMetaData()
                .getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private static boolean columnExists(Connection connection, String table, String column) throws Exception {
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet result = metadata.getColumns(connection.getCatalog(), null, table, column)) {
            return result.next();
        }
    }

    private static boolean constraintExists(Connection connection, String constraint) throws Exception {
        try (var statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM information_schema.table_constraints "
                        + "WHERE LOWER(constraint_name) = LOWER(?)")) {
            statement.setString(1, constraint);
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getInt(1) > 0;
            }
        }
    }
}

-- One-time maintenance for the legacy server whose empty V1 schema was changed by Hibernate.
-- Run only after a verified backup and after confirming Flyway is at V1 and all affected tables are empty.
ALTER TABLE paper_paper DROP COLUMN is_locked;

ALTER TABLE paper_paper DROP COLUMN current_snapshot_id;

ALTER TABLE paper_paper DROP COLUMN template_id;

ALTER TABLE paper_paper DROP COLUMN version;

DROP TABLE IF EXISTS submission_snapshot;

CREATE TABLE sub_submission_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    version_seq INT NOT NULL,
    content_json LONGTEXT NOT NULL,
    snapshot_type VARCHAR(32) NOT NULL,
    operator_id BIGINT NOT NULL,
    operator_role VARCHAR(32) NOT NULL,
    submit_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_snapshot_paper_new
        FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);

CREATE INDEX idx_submission_snapshot_paper
    ON sub_submission_snapshot (paper_id);

ALTER TABLE paper_status_log DROP CHECK paper_status_log_chk_1;

ALTER TABLE paper_status_log DROP CHECK paper_status_log_chk_2;

ALTER TABLE paper_status_log MODIFY COLUMN from_status VARCHAR(32) NULL;

ALTER TABLE paper_status_log MODIFY COLUMN to_status VARCHAR(32) NULL;

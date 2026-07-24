ALTER TABLE paper_paper
    ADD COLUMN is_locked BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE paper_paper
    ADD COLUMN current_snapshot_id BIGINT NULL;

UPDATE paper_paper
SET status = 'completed'
WHERE status = 'approved';

UPDATE review_record
SET from_status = CASE WHEN from_status = 'approved' THEN 'completed' ELSE from_status END,
    to_status = CASE WHEN to_status = 'approved' THEN 'completed' ELSE to_status END
WHERE from_status = 'approved' OR to_status = 'approved';

UPDATE paper_status_log
SET status = CASE WHEN status = 'approved' THEN 'completed' ELSE status END,
    from_status = CASE WHEN from_status = 'approved' THEN 'completed' ELSE from_status END,
    to_status = CASE WHEN to_status = 'approved' THEN 'completed' ELSE to_status END
WHERE status = 'approved' OR from_status = 'approved' OR to_status = 'approved';

ALTER TABLE sub_snapshot
    CHANGE COLUMN snapshot_json content_json LONGTEXT NOT NULL;

ALTER TABLE sub_snapshot
    ADD COLUMN snapshot_type VARCHAR(32) NOT NULL DEFAULT 'student_submit';

ALTER TABLE sub_snapshot
    ADD COLUMN operator_id BIGINT NULL;

ALTER TABLE sub_snapshot
    ADD COLUMN operator_role VARCHAR(32) NOT NULL DEFAULT 'student';

ALTER TABLE sub_snapshot
    ADD COLUMN submit_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);

ALTER TABLE sub_snapshot
    ADD COLUMN is_current BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE sub_snapshot
SET operator_id = teacher_id,
    operator_role = 'teacher',
    submit_time = submitted_at
WHERE operator_id IS NULL;

ALTER TABLE sub_snapshot
    MODIFY COLUMN teacher_id BIGINT NULL;

CREATE TEMPORARY TABLE tmp_snapshot_merge_map (
    paper_id BIGINT NOT NULL,
    legacy_snapshot_id BIGINT NOT NULL,
    version_seq INT NOT NULL,
    canonical_snapshot_id BIGINT NULL,
    PRIMARY KEY (paper_id, legacy_snapshot_id)
);

INSERT INTO tmp_snapshot_merge_map (paper_id, legacy_snapshot_id, version_seq)
SELECT paper_id, id, version_seq
FROM sub_submission_snapshot;

INSERT INTO sub_snapshot (
    paper_id, version_seq, content_json, snapshot_type,
    operator_id, operator_role, submit_time, is_current, created_at, teacher_id
)
SELECT incoming.paper_id,
       incoming.version_seq,
       incoming.content_json,
       incoming.snapshot_type,
       incoming.operator_id,
       incoming.operator_role,
       incoming.submit_time,
       FALSE,
       incoming.created_at,
       NULL
FROM sub_submission_snapshot incoming
WHERE incoming.id = (
          SELECT MIN(representative.id)
          FROM sub_submission_snapshot representative
          WHERE representative.paper_id = incoming.paper_id
            AND representative.version_seq = incoming.version_seq
      )
  AND NOT EXISTS (
      SELECT 1
      FROM sub_snapshot existing
      WHERE existing.paper_id = incoming.paper_id
        AND existing.version_seq = incoming.version_seq
  );

UPDATE tmp_snapshot_merge_map mapping
SET canonical_snapshot_id = (
    SELECT canonical.id
    FROM sub_snapshot canonical
    WHERE canonical.paper_id = mapping.paper_id
      AND canonical.version_seq = mapping.version_seq
);

CREATE TEMPORARY TABLE tmp_snapshot_mapping_guard (
    invalid_count BIGINT NOT NULL,
    CONSTRAINT chk_snapshot_mapping_complete CHECK (invalid_count = 0)
);

INSERT INTO tmp_snapshot_mapping_guard (invalid_count)
SELECT COUNT(*)
FROM tmp_snapshot_merge_map
WHERE canonical_snapshot_id IS NULL;

UPDATE review_record review
SET snapshot_id = COALESCE((
    SELECT mapping.canonical_snapshot_id
    FROM tmp_snapshot_merge_map mapping
    WHERE mapping.paper_id = review.paper_id
      AND mapping.legacy_snapshot_id = review.snapshot_id
), review.snapshot_id);

UPDATE sub_snapshot
SET is_current = FALSE;

CREATE TEMPORARY TABLE tmp_current_snapshot (
    paper_id BIGINT NOT NULL PRIMARY KEY,
    snapshot_id BIGINT NOT NULL UNIQUE
);

INSERT INTO tmp_current_snapshot (paper_id, snapshot_id)
SELECT candidate.paper_id, candidate.id
FROM sub_snapshot candidate
LEFT JOIN sub_snapshot newer
       ON newer.paper_id = candidate.paper_id
      AND (newer.version_seq > candidate.version_seq
           OR (newer.version_seq = candidate.version_seq AND newer.id > candidate.id))
WHERE newer.id IS NULL;

UPDATE sub_snapshot snapshot
SET is_current = TRUE
WHERE snapshot.id IN (SELECT current_snapshot.snapshot_id FROM tmp_current_snapshot current_snapshot);

UPDATE paper_paper paper
SET current_snapshot_id = (
    SELECT current_snapshot.snapshot_id
    FROM tmp_current_snapshot current_snapshot
    WHERE current_snapshot.paper_id = paper.id
);

ALTER TABLE sub_snapshot
    MODIFY COLUMN operator_id BIGINT NOT NULL;

CREATE TEMPORARY TABLE tmp_review_orphan_guard (
    orphan_count BIGINT NOT NULL,
    CONSTRAINT chk_review_snapshot_orphans CHECK (orphan_count = 0)
);

INSERT INTO tmp_review_orphan_guard (orphan_count)
SELECT COUNT(*)
FROM review_record review
LEFT JOIN sub_snapshot snapshot ON snapshot.id = review.snapshot_id
WHERE snapshot.id IS NULL;

ALTER TABLE review_record
    ADD CONSTRAINT fk_review_record_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES sub_snapshot (id) ON DELETE CASCADE;

ALTER TABLE paper_paper
    ADD CONSTRAINT fk_paper_current_snapshot
        FOREIGN KEY (current_snapshot_id) REFERENCES sub_snapshot (id) ON DELETE SET NULL;

DROP TABLE sub_submission_snapshot;

DROP TABLE tmp_review_orphan_guard;
DROP TABLE tmp_current_snapshot;
DROP TABLE tmp_snapshot_mapping_guard;
DROP TABLE tmp_snapshot_merge_map;

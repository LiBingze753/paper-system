ALTER TABLE paper_chapter
    ADD COLUMN lock_version INT NOT NULL DEFAULT 0;

ALTER TABLE res_resource
    ADD COLUMN original_name VARCHAR(255) NULL;

ALTER TABLE res_resource
    ADD COLUMN mime_type VARCHAR(100) NULL;

ALTER TABLE res_resource
    ADD COLUMN size_bytes BIGINT NULL;

ALTER TABLE res_resource
    ADD COLUMN storage_key VARCHAR(255) NULL;

CREATE UNIQUE INDEX uk_resource_storage_key ON res_resource (storage_key);

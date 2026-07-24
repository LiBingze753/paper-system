ALTER TABLE paper_chapter
    ADD COLUMN content_json LONGTEXT NULL;

ALTER TABLE paper_chapter
    ADD COLUMN editable_flag BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE annotation
    ADD COLUMN selected_text TEXT NULL;

ALTER TABLE annotation
    ADD COLUMN anchor_json LONGTEXT NULL;

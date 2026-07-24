CREATE TABLE sys_college (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'enabled',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_sys_college_code UNIQUE (code)
);

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name VARCHAR(64) NOT NULL,
    role VARCHAR(20) NOT NULL,
    college_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'enabled',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_sys_user_username UNIQUE (username),
    CONSTRAINT fk_sys_user_college FOREIGN KEY (college_id) REFERENCES sys_college (id) ON DELETE SET NULL
);
CREATE INDEX idx_sys_user_college ON sys_user (college_id);

CREATE TABLE tm_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    college_id BIGINT NOT NULL,
    paper_type VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'enabled',
    current_version VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_tm_template_college FOREIGN KEY (college_id) REFERENCES sys_college (id)
);
CREATE INDEX idx_tm_template_college_type ON tm_template (college_id, paper_type);

CREATE TABLE tm_template_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id BIGINT NOT NULL,
    version_no VARCHAR(32) NOT NULL,
    structure_json JSON NOT NULL,
    format_json JSON NOT NULL,
    published_at TIMESTAMP(6) NOT NULL,
    published_by BIGINT NULL,
    CONSTRAINT uk_tm_template_version UNIQUE (template_id, version_no),
    CONSTRAINT fk_tm_version_template FOREIGN KEY (template_id) REFERENCES tm_template (id) ON DELETE CASCADE,
    CONSTRAINT fk_tm_version_publisher FOREIGN KEY (published_by) REFERENCES sys_user (id)
);
CREATE INDEX idx_tm_version_template ON tm_template_version (template_id);

CREATE TABLE paper_paper (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    student_id BIGINT NOT NULL,
    teacher_id BIGINT NULL,
    template_version_id BIGINT NOT NULL,
    lock_version INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'draft',
    submitted_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_paper_student FOREIGN KEY (student_id) REFERENCES sys_user (id),
    CONSTRAINT fk_paper_teacher FOREIGN KEY (teacher_id) REFERENCES sys_user (id) ON DELETE SET NULL,
    CONSTRAINT fk_paper_template_version FOREIGN KEY (template_version_id) REFERENCES tm_template_version (id)
);
CREATE INDEX idx_paper_student_status ON paper_paper (student_id, status);
CREATE INDEX idx_paper_teacher_status ON paper_paper (teacher_id, status);
CREATE INDEX idx_paper_template_version ON paper_paper (template_version_id);

CREATE TABLE paper_chapter (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    parent_id BIGINT NULL,
    level_no INT NOT NULL DEFAULT 1,
    sort_order INT NOT NULL DEFAULT 0,
    title VARCHAR(200) NOT NULL,
    content LONGTEXT NULL,
    required_flag BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_chapter_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE,
    CONSTRAINT fk_chapter_parent FOREIGN KEY (parent_id) REFERENCES paper_chapter (id) ON DELETE CASCADE
);
CREATE INDEX idx_chapter_paper_sort ON paper_chapter (paper_id, parent_id, sort_order);

CREATE TABLE res_resource (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    resource_type VARCHAR(10) NOT NULL,
    url VARCHAR(500) NULL,
    table_data JSON NULL,
    caption VARCHAR(200) NULL,
    style_json JSON NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_resource_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE,
    CONSTRAINT fk_resource_chapter FOREIGN KEY (chapter_id) REFERENCES paper_chapter (id) ON DELETE CASCADE
);
CREATE INDEX idx_resource_paper_chapter ON res_resource (paper_id, chapter_id);

CREATE TABLE ref_reference (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    authors VARCHAR(500) NOT NULL,
    title VARCHAR(300) NOT NULL,
    source VARCHAR(200) NULL,
    publication_year INT NULL,
    volume VARCHAR(50) NULL,
    issue_no VARCHAR(50) NULL,
    pages VARCHAR(50) NULL,
    doi VARCHAR(200) NULL,
    order_no INT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_reference_order UNIQUE (paper_id, order_no),
    CONSTRAINT fk_reference_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_reference_paper_order ON ref_reference (paper_id, order_no);

CREATE TABLE ref_citation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    reference_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    anchor_pos VARCHAR(100) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_citation_anchor UNIQUE (paper_id, reference_id, chapter_id, anchor_pos),
    CONSTRAINT fk_citation_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE,
    CONSTRAINT fk_citation_reference FOREIGN KEY (reference_id) REFERENCES ref_reference (id),
    CONSTRAINT fk_citation_chapter FOREIGN KEY (chapter_id) REFERENCES paper_chapter (id) ON DELETE CASCADE
);
CREATE INDEX idx_citation_chapter ON ref_citation (chapter_id);

CREATE TABLE sub_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    snapshot_json LONGTEXT NOT NULL,
    version_seq INT NOT NULL,
    submitted_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    teacher_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_snapshot_version UNIQUE (paper_id, version_seq),
    CONSTRAINT fk_snapshot_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE,
    CONSTRAINT fk_snapshot_teacher FOREIGN KEY (teacher_id) REFERENCES sys_user (id)
);
CREATE INDEX idx_snapshot_paper_seq ON sub_snapshot (paper_id, version_seq);

CREATE TABLE rev_review (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    snapshot_id BIGINT NOT NULL,
    chapter_id BIGINT NULL,
    annotations JSON NULL,
    comment_text TEXT NULL,
    score DECIMAL(5, 2) NULL,
    grade VARCHAR(10) NULL,
    review_result VARCHAR(20) NOT NULL,
    return_reason TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_review_snapshot FOREIGN KEY (snapshot_id) REFERENCES sub_snapshot (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_chapter FOREIGN KEY (chapter_id) REFERENCES paper_chapter (id) ON DELETE SET NULL
);
CREATE INDEX idx_review_snapshot ON rev_review (snapshot_id);

CREATE TABLE annotation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    chapter_id VARCHAR(64) NOT NULL,
    range_start INT NOT NULL,
    range_end INT NOT NULL,
    content TEXT NOT NULL,
    creator_id BIGINT NOT NULL,
    snapshot_version INT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'unresolved',
    reply_content TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NULL,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_annotation_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_annotation_paper ON annotation (paper_id);

CREATE TABLE review_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    snapshot_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    comment TEXT NULL,
    score DECIMAL(5, 2) NULL,
    grade VARCHAR(32) NULL,
    return_reason VARCHAR(255) NULL,
    from_status VARCHAR(32) NOT NULL,
    to_status VARCHAR(32) NOT NULL,
    summary VARCHAR(255) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_review_record_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_review_record_paper ON review_record (paper_id);

CREATE TABLE paper_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    operator_id BIGINT NOT NULL,
    operator_role VARCHAR(32) NOT NULL,
    comment TEXT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_status_log_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_status_log_paper ON paper_status_log (paper_id);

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
    CONSTRAINT fk_snapshot_paper_new FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_submission_snapshot_paper ON sub_submission_snapshot (paper_id);

CREATE TABLE exp_export_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id BIGINT NOT NULL,
    export_type VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'pending',
    file_path VARCHAR(500) NULL,
    error_message TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_export_paper FOREIGN KEY (paper_id) REFERENCES paper_paper (id) ON DELETE CASCADE
);
CREATE INDEX idx_export_paper_type ON exp_export_task (paper_id, export_type);

CREATE TABLE audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    operation VARCHAR(50) NOT NULL,
    ip_address VARCHAR(45) NULL,
    detail TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE SET NULL
);
CREATE INDEX idx_audit_user_time ON audit_log (user_id, created_at);
CREATE INDEX idx_audit_operation ON audit_log (operation);

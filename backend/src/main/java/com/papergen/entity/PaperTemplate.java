package com.papergen.entity;

import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "tm_template")
public class PaperTemplate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "college_id", nullable = false)
    private Long collegeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "paper_type", nullable = false, length = 32)
    private PaperType paperType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnableStatus status = EnableStatus.enabled;

    @Column(name = "current_version", nullable = false, length = 32)
    private String currentVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public PaperType getPaperType() { return paperType; }
    public void setPaperType(PaperType paperType) { this.paperType = paperType; }
    public EnableStatus getStatus() { return status; }
    public void setStatus(EnableStatus status) { this.status = status; }
    public String getCurrentVersion() { return currentVersion; }
    public void setCurrentVersion(String currentVersion) { this.currentVersion = currentVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

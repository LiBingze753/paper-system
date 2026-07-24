package com.papergen.entity;

import com.papergen.domain.AnnotationStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "annotation")
public class Annotation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paper_id", nullable = false)
    private Long paperId;

    @Column(name = "chapter_id", nullable = false, length = 64)
    private String chapterId;

    @Column(name = "range_start", nullable = false)
    private Integer rangeStart;

    @Column(name = "range_end", nullable = false)
    private Integer rangeEnd;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "snapshot_version")
    private Integer snapshotVersion;

    @Column(name = "selected_text", columnDefinition = "text")
    private String selectedText;

    @Column(name = "anchor_json", columnDefinition = "LONGTEXT")
    private String anchorJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AnnotationStatus status = AnnotationStatus.unresolved;

    @Column(name = "reply_content", columnDefinition = "text")
    private String replyContent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "is_deleted", nullable = false)
    private Boolean deleted = false;

    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public String getChapterId() { return chapterId; }
    public void setChapterId(String chapterId) { this.chapterId = chapterId; }
    public Integer getRangeStart() { return rangeStart; }
    public void setRangeStart(Integer rangeStart) { this.rangeStart = rangeStart; }
    public Integer getRangeEnd() { return rangeEnd; }
    public void setRangeEnd(Integer rangeEnd) { this.rangeEnd = rangeEnd; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Long getCreatorId() { return creatorId; }
    public void setCreatorId(Long creatorId) { this.creatorId = creatorId; }
    public Integer getSnapshotVersion() { return snapshotVersion; }
    public void setSnapshotVersion(Integer snapshotVersion) { this.snapshotVersion = snapshotVersion; }
    public String getSelectedText() { return selectedText; }
    public void setSelectedText(String selectedText) { this.selectedText = selectedText; }
    public String getAnchorJson() { return anchorJson; }
    public void setAnchorJson(String anchorJson) { this.anchorJson = anchorJson; }
    public AnnotationStatus getStatus() { return status; }
    public void setStatus(AnnotationStatus status) { this.status = status; }
    public String getReplyContent() { return replyContent; }
    public void setReplyContent(String replyContent) { this.replyContent = replyContent; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Boolean getDeleted() { return deleted; }
    public void setDeleted(Boolean deleted) { this.deleted = deleted; }
}

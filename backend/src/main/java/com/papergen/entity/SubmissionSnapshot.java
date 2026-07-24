package com.papergen.entity;

import com.papergen.domain.OperatorRole;
import com.papergen.domain.SnapshotType;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "sub_snapshot")
public class SubmissionSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paper_id", nullable = false)
    private Long paperId;

    @Column(name = "version_seq", nullable = false)
    private Integer version;

    @Column(name = "content_json", nullable = false, columnDefinition = "LONGTEXT")
    private String contentJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "snapshot_type", nullable = false, length = 32)
    private SnapshotType snapshotType = SnapshotType.student_submit;

    @Column(name = "operator_id", nullable = false)
    private Long operatorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operator_role", nullable = false, length = 32)
    private OperatorRole operatorRole;

    @Column(name = "submit_time", nullable = false)
    private Instant submitTime;

    @Column(name = "is_current", nullable = false)
    private Boolean current = false;

    @PrePersist
    public void prePersist() {
        if (submitTime == null) {
            submitTime = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getContentJson() { return contentJson; }
    public void setContentJson(String contentJson) { this.contentJson = contentJson; }
    public SnapshotType getSnapshotType() { return snapshotType; }
    public void setSnapshotType(SnapshotType snapshotType) { this.snapshotType = snapshotType; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public OperatorRole getOperatorRole() { return operatorRole; }
    public void setOperatorRole(OperatorRole operatorRole) { this.operatorRole = operatorRole; }
    public Instant getSubmitTime() { return submitTime; }
    public void setSubmitTime(Instant submitTime) { this.submitTime = submitTime; }
    public Boolean getCurrent() { return current; }
    public void setCurrent(Boolean current) { this.current = current; }
}

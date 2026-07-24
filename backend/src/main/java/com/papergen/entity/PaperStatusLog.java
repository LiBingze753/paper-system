package com.papergen.entity;

import com.papergen.domain.OperatorRole;
import com.papergen.domain.PaperStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "paper_status_log")
public class PaperStatusLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paper_id", nullable = false)
    private Long paperId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PaperStatus status;

    @Column(name = "operator_id", nullable = false)
    private Long operatorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operator_role", nullable = false, length = 32)
    private OperatorRole operatorRole;

    @Column(columnDefinition = "text")
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private PaperStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 32)
    private PaperStatus toStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public PaperStatus getStatus() { return status; }
    public void setStatus(PaperStatus status) { this.status = status; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public OperatorRole getOperatorRole() { return operatorRole; }
    public void setOperatorRole(OperatorRole operatorRole) { this.operatorRole = operatorRole; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public PaperStatus getFromStatus() { return fromStatus; }
    public void setFromStatus(PaperStatus fromStatus) { this.fromStatus = fromStatus; }
    public PaperStatus getToStatus() { return toStatus; }
    public void setToStatus(PaperStatus toStatus) { this.toStatus = toStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

package com.papergen.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "ref_reference")
public class Reference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paper_id", nullable = false)
    private Long paperId;

    @Column(nullable = false, length = 500)
    private String authors;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(name = "reference_type", nullable = false, length = 16)
    private String referenceType = "J";

    @Column(length = 200)
    private String source;

    @Column(name = "publication_year")
    private Integer publicationYear;

    @Column(length = 50)
    private String volume;

    @Column(name = "issue_no", length = 50)
    private String issueNo;

    @Column(length = 50)
    private String pages;

    @Column(length = 200)
    private String doi;

    @Column(length = 200)
    private String publisher;

    @Column(name = "publication_place", length = 200)
    private String publicationPlace;

    @Column(length = 1000)
    private String url;

    @Column(name = "accessed_date", length = 32)
    private String accessedDate;

    @Column(name = "order_no", nullable = false)
    private Integer orderNo;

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
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public String getAuthors() { return authors; }
    public void setAuthors(String authors) { this.authors = authors; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Integer getPublicationYear() { return publicationYear; }
    public void setPublicationYear(Integer publicationYear) { this.publicationYear = publicationYear; }
    public String getVolume() { return volume; }
    public void setVolume(String volume) { this.volume = volume; }
    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }
    public String getPages() { return pages; }
    public void setPages(String pages) { this.pages = pages; }
    public String getDoi() { return doi; }
    public void setDoi(String doi) { this.doi = doi; }
    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }
    public String getPublicationPlace() { return publicationPlace; }
    public void setPublicationPlace(String publicationPlace) { this.publicationPlace = publicationPlace; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getAccessedDate() { return accessedDate; }
    public void setAccessedDate(String accessedDate) { this.accessedDate = accessedDate; }
    public Integer getOrderNo() { return orderNo; }
    public void setOrderNo(Integer orderNo) { this.orderNo = orderNo; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

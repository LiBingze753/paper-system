package com.papergen.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReferenceCreateRequest {
    @Size(max = 16)
    private String referenceType;

    @NotBlank(message = "作者不能为空")
    @Size(max = 500, message = "作者不能超过500个字符")
    private String authors;

    @NotBlank(message = "文献标题不能为空")
    @Size(max = 300, message = "文献标题不能超过300个字符")
    private String title;

    @Size(max = 200, message = "来源不能超过200个字符")
    private String source;

    @Min(value = 1000, message = "出版年份不合法")
    @Max(value = 9999, message = "出版年份不合法")
    private Integer publicationYear;

    @Size(max = 50, message = "卷号不能超过50个字符")
    private String volume;

    @Size(max = 50, message = "期号不能超过50个字符")
    private String issueNo;

    @Size(max = 50, message = "页码不能超过50个字符")
    private String pages;

    @Size(max = 200, message = "DOI不能超过200个字符")
    private String doi;

    @Size(max = 200)
    private String publisher;

    @Size(max = 200)
    private String publicationPlace;

    @Size(max = 1000)
    private String url;

    @Size(max = 32)
    private String accessedDate;

    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public String getAuthors() { return authors; }
    public void setAuthors(String authors) { this.authors = authors; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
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
}

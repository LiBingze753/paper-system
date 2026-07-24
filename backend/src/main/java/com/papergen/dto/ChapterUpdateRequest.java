package com.papergen.dto;

import jakarta.validation.constraints.NotNull;

public class ChapterUpdateRequest {
    private String content;
    private String contentJson;
    @NotNull(message = "lockVersion不能为空")
    private Integer lockVersion;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getContentJson() { return contentJson; }
    public void setContentJson(String contentJson) { this.contentJson = contentJson; }
    public Integer getLockVersion() { return lockVersion; }
    public void setLockVersion(Integer lockVersion) { this.lockVersion = lockVersion; }
}

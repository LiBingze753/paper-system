package com.papergen.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class PaperSubmitRequest {
    @NotNull(message = "paperId不能为空")
    private Long paperId;

    @Size(min = 1, message = "内容不能为空")
    private String contentJson;

    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public String getContentJson() { return contentJson; }
    public void setContentJson(String contentJson) { this.contentJson = contentJson; }
}

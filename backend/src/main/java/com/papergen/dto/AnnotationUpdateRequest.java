package com.papergen.dto;

import com.papergen.domain.AnnotationStatus;
import jakarta.validation.constraints.NotBlank;

public class AnnotationUpdateRequest {
    @NotBlank(message = "批注内容不能为空")
    private String content;

    private AnnotationStatus status;
    private String replyContent;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public AnnotationStatus getStatus() { return status; }
    public void setStatus(AnnotationStatus status) { this.status = status; }
    public String getReplyContent() { return replyContent; }
    public void setReplyContent(String replyContent) { this.replyContent = replyContent; }
}

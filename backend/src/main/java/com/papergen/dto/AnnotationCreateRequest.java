package com.papergen.dto;

import com.papergen.domain.AnnotationStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class AnnotationCreateRequest {
    @NotNull(message = "paperId不能为空")
    private Long paperId;

    @NotBlank(message = "章节ID不能为空")
    private String chapterId;

    @NotNull(message = "rangeStart不能为空")
    @Min(value = 0, message = "rangeStart不能小于0")
    private Integer rangeStart;

    @NotNull(message = "rangeEnd不能为空")
    @Min(value = 0, message = "rangeEnd不能小于0")
    private Integer rangeEnd;

    @NotBlank(message = "批注内容不能为空")
    private String content;

    private AnnotationStatus status;
    private String replyContent;
    private String selectedText;
    private String anchorJson;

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
    public AnnotationStatus getStatus() { return status; }
    public void setStatus(AnnotationStatus status) { this.status = status; }
    public String getReplyContent() { return replyContent; }
    public void setReplyContent(String replyContent) { this.replyContent = replyContent; }
    public String getSelectedText() { return selectedText; }
    public void setSelectedText(String selectedText) { this.selectedText = selectedText; }
    public String getAnchorJson() { return anchorJson; }
    public void setAnchorJson(String anchorJson) { this.anchorJson = anchorJson; }
}

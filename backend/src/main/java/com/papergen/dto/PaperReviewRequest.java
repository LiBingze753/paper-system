package com.papergen.dto;

import com.papergen.domain.ReviewAction;
import com.papergen.domain.ReviewGrade;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class PaperReviewRequest {
    @NotNull(message = "paperId不能为空")
    private Long paperId;

    @NotNull(message = "action不能为空")
    private ReviewAction action;

    private String comment;

    @DecimalMin(value = "0.0", message = "得分不能低于0")
    @DecimalMax(value = "100.0", message = "得分不能超过100")
    private BigDecimal score;

    private ReviewGrade grade;

    private String returnReason;

    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public ReviewAction getAction() { return action; }
    public void setAction(ReviewAction action) { this.action = action; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public ReviewGrade getGrade() { return grade; }
    public void setGrade(ReviewGrade grade) { this.grade = grade; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
}

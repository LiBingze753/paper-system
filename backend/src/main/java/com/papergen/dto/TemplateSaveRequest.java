package com.papergen.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class TemplateSaveRequest {
    @NotBlank(message = "模板名称不能为空")
    private String name;
    @NotNull(message = "学院不能为空")
    private Long collegeId;
    @NotNull(message = "论文类型不能为空")
    private PaperType paperType;
    private EnableStatus status = EnableStatus.enabled;
    @NotNull(message = "structure 不能为空")
    private JsonNode structure;
    @NotNull(message = "format 不能为空")
    private JsonNode format;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public PaperType getPaperType() { return paperType; }
    public void setPaperType(PaperType paperType) { this.paperType = paperType; }
    public EnableStatus getStatus() { return status; }
    public void setStatus(EnableStatus status) { this.status = status; }
    public JsonNode getStructure() { return structure; }
    public void setStructure(JsonNode structure) { this.structure = structure; }
    public JsonNode getFormat() { return format; }
    public void setFormat(JsonNode format) { this.format = format; }
}

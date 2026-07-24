package com.papergen.dto;

import com.papergen.domain.EnableStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CollegeRequest {
    @NotBlank(message = "学院名称不能为空")
    private String name;
    @NotBlank(message = "学院编码不能为空")
    private String code;
    @NotNull(message = "状态不能为空")
    private EnableStatus status;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public EnableStatus getStatus() { return status; }
    public void setStatus(EnableStatus status) { this.status = status; }
}

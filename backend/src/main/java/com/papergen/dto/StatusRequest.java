package com.papergen.dto;

import com.papergen.domain.EnableStatus;
import jakarta.validation.constraints.NotNull;

public class StatusRequest {
    @NotNull(message = "状态不能为空")
    private EnableStatus status;

    public EnableStatus getStatus() { return status; }
    public void setStatus(EnableStatus status) { this.status = status; }
}

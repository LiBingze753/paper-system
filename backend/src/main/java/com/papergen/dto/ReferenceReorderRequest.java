package com.papergen.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public class ReferenceReorderRequest {
    @NotNull(message = "参考文献顺序不能为空")
    private List<Long> referenceIds;

    public List<Long> getReferenceIds() { return referenceIds; }
    public void setReferenceIds(List<Long> referenceIds) { this.referenceIds = referenceIds; }
}

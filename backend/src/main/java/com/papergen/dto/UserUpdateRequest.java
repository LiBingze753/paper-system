package com.papergen.dto;

import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class UserUpdateRequest {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 64)
    private String name;

    @NotNull(message = "角色不能为空")
    private UserRole role;

    private Long collegeId;

    private EnableStatus status;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public Long getCollegeId() { return collegeId; }
    public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
    public EnableStatus getStatus() { return status; }
    public void setStatus(EnableStatus status) { this.status = status; }
}

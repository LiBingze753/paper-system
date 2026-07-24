package com.papergen.dto;

import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import com.papergen.entity.SysUser;

public class UserView {
    private Long id;
    private String username;
    private String name;
    private UserRole role;
    private Long collegeId;
    private EnableStatus status;

    public static UserView from(SysUser u) {
        UserView v = new UserView();
        v.id = u.getId();
        v.username = u.getUsername();
        v.name = u.getName();
        v.role = u.getRole();
        v.collegeId = u.getCollegeId();
        v.status = u.getStatus();
        return v;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getName() { return name; }
    public UserRole getRole() { return role; }
    public Long getCollegeId() { return collegeId; }
    public EnableStatus getStatus() { return status; }
}

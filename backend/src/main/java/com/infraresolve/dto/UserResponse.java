package com.infraresolve.dto;

import com.infraresolve.entity.User;
import com.infraresolve.enums.Role;

public class UserResponse {

    private final Long id;
    private final String name;
    private final String email;
    private final Role role;
    private final Long departmentId;
    private final String departmentName;
    private final boolean active;

    public UserResponse(
            Long id,
            String name,
            String email,
            Role role,
            Long departmentId,
            String departmentName,
            boolean active) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.active = active;
    }

    public static UserResponse from(User user) {
        Long deptId = user.getDepartment() != null ? user.getDepartment().getId() : null;
        String deptName = user.getDepartment() != null ? user.getDepartment().getName() : null;
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                deptId,
                deptName,
                user.isActive()
        );
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public boolean isActive() {
        return active;
    }
}

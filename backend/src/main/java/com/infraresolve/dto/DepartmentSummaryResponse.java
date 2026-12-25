package com.infraresolve.dto;

public class DepartmentSummaryResponse {

    private final Long id;
    private final String name;

    public DepartmentSummaryResponse(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}

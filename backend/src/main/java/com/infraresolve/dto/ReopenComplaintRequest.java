package com.infraresolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReopenComplaintRequest {

    @NotBlank(message = "Reopening reason is required")
    @Size(max = 2000, message = "Reopening reason must be at most 2000 characters")
    private String reason;

    public ReopenComplaintRequest() {
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}

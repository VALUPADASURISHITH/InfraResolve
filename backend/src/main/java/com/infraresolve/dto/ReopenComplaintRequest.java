package com.infraresolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public class ReopenComplaintRequest {

    @NotBlank(message = "Reopening reason is required")
    @Size(max = 2000, message = "Reopening reason must be at most 2000 characters")
    private String reason;

    @NotNull(message = "expectedResolvedAt is required")
    private Instant expectedResolvedAt;

    public ReopenComplaintRequest() {
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Instant getExpectedResolvedAt() {
        return expectedResolvedAt;
    }

    public void setExpectedResolvedAt(Instant expectedResolvedAt) {
        this.expectedResolvedAt = expectedResolvedAt;
    }
}

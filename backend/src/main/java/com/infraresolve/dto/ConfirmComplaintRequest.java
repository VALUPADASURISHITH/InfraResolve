package com.infraresolve.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public class ConfirmComplaintRequest {

    @NotNull(message = "expectedResolvedAt is required")
    private Instant expectedResolvedAt;

    public ConfirmComplaintRequest() {
    }

    public Instant getExpectedResolvedAt() {
        return expectedResolvedAt;
    }

    public void setExpectedResolvedAt(Instant expectedResolvedAt) {
        this.expectedResolvedAt = expectedResolvedAt;
    }
}

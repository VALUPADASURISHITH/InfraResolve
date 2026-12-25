package com.infraresolve.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public class UpdateExpectedResolutionRequest {

    @NotNull(message = "Expected resolution date is required")
    @Future(message = "Expected resolution date must be in the future")
    private Instant expectedResolutionAt;

    public Instant getExpectedResolutionAt() {
        return expectedResolutionAt;
    }

    public void setExpectedResolutionAt(Instant expectedResolutionAt) {
        this.expectedResolutionAt = expectedResolutionAt;
    }
}

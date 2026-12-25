package com.infraresolve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ResolveComplaintRequest {

    @NotBlank(message = "Resolution note is required")
    @Size(max = 2000, message = "Resolution note must not exceed 2000 characters")
    private String resolutionNote;

    public String getResolutionNote() {
        return resolutionNote;
    }

    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote == null ? null : resolutionNote.trim();
    }
}

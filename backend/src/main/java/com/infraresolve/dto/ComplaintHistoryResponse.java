package com.infraresolve.dto;

import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import java.time.Instant;

public class ComplaintHistoryResponse {

    private final Long id;
    private final ComplaintAction action;
    private final ComplaintStatus oldStatus;
    private final ComplaintStatus newStatus;
    private final Long actorId;
    private final String actorName;
    private final String note;
    private final String evidencePhotoUrl;
    private final Instant createdAt;

    public ComplaintHistoryResponse(
            Long id,
            ComplaintAction action,
            ComplaintStatus oldStatus,
            ComplaintStatus newStatus,
            Long actorId,
            String actorName,
            String note,
            String evidencePhotoUrl,
            Instant createdAt) {
        this.id = id;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actorId = actorId;
        this.actorName = actorName;
        this.note = note;
        this.evidencePhotoUrl = evidencePhotoUrl;
        this.createdAt = createdAt;
    }

    public static ComplaintHistoryResponse from(ComplaintHistory history) {
        Long actorId = history.getActor() != null ? history.getActor().getId() : null;
        String actorName = history.getActor() != null ? history.getActor().getName() : null;
        String evidenceUrl = (history.getAction() == ComplaintAction.RESOLVED
                && history.getEvidencePhotoPath() != null
                && !history.getEvidencePhotoPath().isBlank())
                ? "/api/complaints/" + history.getComplaint().getId()
                        + "/history/" + history.getId() + "/photo"
                : null;
        return new ComplaintHistoryResponse(
                history.getId(),
                history.getAction(),
                history.getOldStatus(),
                history.getNewStatus(),
                actorId,
                actorName,
                history.getNote(),
                evidenceUrl,
                history.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public ComplaintAction getAction() {
        return action;
    }

    public ComplaintStatus getOldStatus() {
        return oldStatus;
    }

    public ComplaintStatus getNewStatus() {
        return newStatus;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getNote() {
        return note;
    }

    public String getEvidencePhotoUrl() {
        return evidencePhotoUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

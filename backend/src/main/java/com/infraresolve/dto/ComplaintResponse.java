package com.infraresolve.dto;

import com.infraresolve.entity.Complaint;
import com.infraresolve.enums.ComplaintPriority;
import com.infraresolve.enums.ComplaintStatus;
import java.time.Instant;

public class ComplaintResponse {

    private final Long id;
    private final String title;
    private final String description;
    private final String location;
    private final Long categoryId;
    private final String categoryName;
    private final Long reporterId;
    private final String reporterName;
    private final Long departmentId;
    private final String departmentName;
    private final ComplaintStatus status;
    private final ComplaintPriority priority;
    private final long voteCount;
    private final long affectedUserCount;
    private final String beforePhotoUrl;
    private final String afterPhotoUrl;
    private final String resolutionNote;
    private final Instant expectedResolutionAt;
    private final Instant firstResponseAt;
    private final Instant escalatedAt;
    private final Instant resolvedAt;
    private final Instant closedAt;
    private final Instant createdAt;
    private final Instant updatedAt;

    public ComplaintResponse(
            Long id,
            String title,
            String description,
            String location,
            Long categoryId,
            String categoryName,
            Long reporterId,
            String reporterName,
            Long departmentId,
            String departmentName,
            ComplaintStatus status,
            ComplaintPriority priority,
            long voteCount,
            long affectedUserCount,
            String beforePhotoUrl,
            String afterPhotoUrl,
            String resolutionNote,
            Instant expectedResolutionAt,
            Instant firstResponseAt,
            Instant escalatedAt,
            Instant resolvedAt,
            Instant closedAt,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.location = location;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.status = status;
        this.priority = priority;
        this.voteCount = voteCount;
        this.affectedUserCount = affectedUserCount;
        this.beforePhotoUrl = beforePhotoUrl;
        this.afterPhotoUrl = afterPhotoUrl;
        this.resolutionNote = resolutionNote;
        this.expectedResolutionAt = expectedResolutionAt;
        this.firstResponseAt = firstResponseAt;
        this.escalatedAt = escalatedAt;
        this.resolvedAt = resolvedAt;
        this.closedAt = closedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ComplaintResponse from(Complaint complaint) {
        return from(complaint, 0L);
    }

    public static ComplaintResponse from(Complaint complaint, long voteCount) {
        Long deptId = complaint.getDepartment() != null ? complaint.getDepartment().getId() : null;
        String deptName = complaint.getDepartment() != null ? complaint.getDepartment().getName() : null;
        String afterUrl = complaint.getAfterPhotoPath() != null
                ? "/api/complaints/" + complaint.getId() + "/after-photo"
                : null;
        return new ComplaintResponse(
                complaint.getId(),
                complaint.getTitle(),
                complaint.getDescription(),
                complaint.getLocation(),
                complaint.getCategory().getId(),
                complaint.getCategory().getName(),
                complaint.getReporter().getId(),
                complaint.getReporter().getName(),
                deptId,
                deptName,
                complaint.getStatus(),
                complaint.getPriority(),
                voteCount,
                voteCount + 1L,
                "/api/complaints/" + complaint.getId() + "/photo",
                afterUrl,
                complaint.getResolutionNote(),
                complaint.getExpectedResolutionAt(),
                complaint.getFirstResponseAt(),
                complaint.getEscalatedAt(),
                complaint.getResolvedAt(),
                complaint.getClosedAt(),
                complaint.getCreatedAt(),
                complaint.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getLocation() {
        return location;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public Long getReporterId() {
        return reporterId;
    }

    public String getReporterName() {
        return reporterName;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public ComplaintStatus getStatus() {
        return status;
    }

    public ComplaintPriority getPriority() {
        return priority;
    }

    public long getVoteCount() {
        return voteCount;
    }

    public long getAffectedUserCount() {
        return affectedUserCount;
    }

    public String getBeforePhotoUrl() {
        return beforePhotoUrl;
    }

    public String getAfterPhotoUrl() {
        return afterPhotoUrl;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public Instant getExpectedResolutionAt() {
        return expectedResolutionAt;
    }

    public Instant getFirstResponseAt() {
        return firstResponseAt;
    }

    public Instant getEscalatedAt() {
        return escalatedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

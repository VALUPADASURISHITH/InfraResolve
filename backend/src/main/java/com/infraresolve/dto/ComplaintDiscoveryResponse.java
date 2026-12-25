package com.infraresolve.dto;

import com.infraresolve.entity.Complaint;
import com.infraresolve.enums.ComplaintPriority;
import com.infraresolve.enums.ComplaintStatus;
import java.time.Instant;

public class ComplaintDiscoveryResponse {

    private final Long id;
    private final String title;
    private final String location;
    private final Long categoryId;
    private final String categoryName;
    private final String departmentName;
    private final ComplaintStatus status;
    private final ComplaintPriority priority;
    private final long voteCount;
    private final long affectedUserCount;
    private final boolean votedByMe;
    private final boolean reportedByMe;
    private final Instant createdAt;

    public ComplaintDiscoveryResponse(
            Long id,
            String title,
            String location,
            Long categoryId,
            String categoryName,
            String departmentName,
            ComplaintStatus status,
            ComplaintPriority priority,
            long voteCount,
            long affectedUserCount,
            boolean votedByMe,
            boolean reportedByMe,
            Instant createdAt) {
        this.id = id;
        this.title = title;
        this.location = location;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.departmentName = departmentName;
        this.status = status;
        this.priority = priority;
        this.voteCount = voteCount;
        this.affectedUserCount = affectedUserCount;
        this.votedByMe = votedByMe;
        this.reportedByMe = reportedByMe;
        this.createdAt = createdAt;
    }

    public static ComplaintDiscoveryResponse from(
            Complaint complaint,
            long voteCount,
            boolean votedByMe,
            boolean reportedByMe) {
        String deptName = complaint.getDepartment() != null ? complaint.getDepartment().getName() : null;
        return new ComplaintDiscoveryResponse(
                complaint.getId(),
                complaint.getTitle(),
                complaint.getLocation(),
                complaint.getCategory().getId(),
                complaint.getCategory().getName(),
                deptName,
                complaint.getStatus(),
                complaint.getPriority(),
                voteCount,
                voteCount + 1L,
                votedByMe,
                reportedByMe,
                complaint.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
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

    public boolean isVotedByMe() {
        return votedByMe;
    }

    public boolean isReportedByMe() {
        return reportedByMe;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

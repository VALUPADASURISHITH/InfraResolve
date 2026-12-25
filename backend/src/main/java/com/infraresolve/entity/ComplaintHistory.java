package com.infraresolve.entity;

import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "complaint_history")
public class ComplaintHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ComplaintAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 30)
    private ComplaintStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private ComplaintStatus newStatus;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "evidence_photo_path", length = 500)
    private String evidencePhotoPath;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ComplaintHistory() {
    }

    public ComplaintHistory(
            Complaint complaint,
            User actor,
            ComplaintAction action,
            ComplaintStatus oldStatus,
            ComplaintStatus newStatus,
            String note) {
        this.complaint = complaint;
        this.actor = actor;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.note = note;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Complaint getComplaint() {
        return complaint;
    }

    public void setComplaint(Complaint complaint) {
        this.complaint = complaint;
    }

    public User getActor() {
        return actor;
    }

    public void setActor(User actor) {
        this.actor = actor;
    }

    public ComplaintAction getAction() {
        return action;
    }

    public void setAction(ComplaintAction action) {
        this.action = action;
    }

    public ComplaintStatus getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(ComplaintStatus oldStatus) {
        this.oldStatus = oldStatus;
    }

    public ComplaintStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(ComplaintStatus newStatus) {
        this.newStatus = newStatus;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getEvidencePhotoPath() {
        return evidencePhotoPath;
    }

    public void setEvidencePhotoPath(String evidencePhotoPath) {
        this.evidencePhotoPath = evidencePhotoPath;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}

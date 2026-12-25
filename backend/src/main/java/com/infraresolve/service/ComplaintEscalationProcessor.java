package com.infraresolve.service;

import com.infraresolve.entity.Complaint;
import com.infraresolve.entity.ComplaintHistory;
import com.infraresolve.enums.ComplaintAction;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.repository.ComplaintHistoryRepository;
import com.infraresolve.repository.ComplaintRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Processes a single complaint escalation inside its own database transaction.
 */
@Service
public class ComplaintEscalationProcessor {

    public static final String ESCALATION_NOTE =
            "Automatically escalated because no department response was received within 48 hours.";

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository complaintHistoryRepository;

    public ComplaintEscalationProcessor(
            ComplaintRepository complaintRepository,
            ComplaintHistoryRepository complaintHistoryRepository) {
        this.complaintRepository = complaintRepository;
        this.complaintHistoryRepository = complaintHistoryRepository;
    }

    @Transactional
    public boolean escalateComplaint(Long complaintId, Instant now) {
        Optional<Complaint> optionalComplaint = complaintRepository.findByIdForUpdate(complaintId);
        if (optionalComplaint.isEmpty()) {
            return false;
        }

        Complaint complaint = optionalComplaint.get();
        Instant cutoff = now.minus(ComplaintEscalationService.ESCALATION_THRESHOLD);

        if (!isEligible(complaint, cutoff)) {
            return false;
        }

        complaint.setEscalatedAt(now);
        Complaint saved = complaintRepository.saveAndFlush(complaint);

        ComplaintHistory history = new ComplaintHistory(
                saved,
                null,
                ComplaintAction.ESCALATED,
                saved.getStatus(),
                saved.getStatus(),
                ESCALATION_NOTE
        );
        complaintHistoryRepository.saveAndFlush(history);
        return true;
    }

    private boolean isEligible(Complaint complaint, Instant cutoff) {
        ComplaintStatus status = complaint.getStatus();
        if (status != ComplaintStatus.REPORTED && status != ComplaintStatus.ASSIGNED) {
            return false;
        }
        if (complaint.getFirstResponseAt() != null || complaint.getEscalatedAt() != null) {
            return false;
        }
        return !complaint.getCreatedAt().isAfter(cutoff);
    }
}

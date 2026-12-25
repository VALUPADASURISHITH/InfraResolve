package com.infraresolve.service;

import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.repository.ComplaintRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Finds overdue unacknowledged complaints and delegates each escalation to its own transaction.
 */
@Service
public class ComplaintEscalationService {

    private static final Logger logger = LoggerFactory.getLogger(ComplaintEscalationService.class);

    public static final Duration ESCALATION_THRESHOLD = Duration.ofHours(48);
    public static final int BATCH_SIZE = 100;
    public static final List<ComplaintStatus> ELIGIBLE_STATUSES = List.of(
            ComplaintStatus.REPORTED,
            ComplaintStatus.ASSIGNED
    );

    private final ComplaintRepository complaintRepository;
    private final ComplaintEscalationProcessor complaintEscalationProcessor;

    public ComplaintEscalationService(
            ComplaintRepository complaintRepository,
            ComplaintEscalationProcessor complaintEscalationProcessor) {
        this.complaintRepository = complaintRepository;
        this.complaintEscalationProcessor = complaintEscalationProcessor;
    }

    public int escalateOverdueComplaints() {
        return escalateOverdueComplaints(Instant.now());
    }

    public int escalateOverdueComplaints(Instant now) {
        Instant cutoff = now.minus(ESCALATION_THRESHOLD);
        List<Long> candidateIds = complaintRepository.findEscalationCandidateIds(
                ELIGIBLE_STATUSES,
                cutoff,
                PageRequest.of(0, BATCH_SIZE)
        );

        int escalatedCount = 0;
        for (Long candidateId : candidateIds) {
            try {
                if (complaintEscalationProcessor.escalateComplaint(candidateId, now)) {
                    escalatedCount++;
                }
            } catch (RuntimeException ex) {
                logger.warn("Failed to escalate complaint id={}: {}", candidateId, ex.getClass().getSimpleName());
            }
        }
        return escalatedCount;
    }
}

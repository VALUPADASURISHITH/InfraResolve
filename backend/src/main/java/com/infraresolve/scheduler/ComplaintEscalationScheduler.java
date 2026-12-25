package com.infraresolve.scheduler;

import com.infraresolve.service.ComplaintEscalationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.escalation.enabled", havingValue = "true", matchIfMissing = true)
public class ComplaintEscalationScheduler {

    private final ComplaintEscalationService complaintEscalationService;

    public ComplaintEscalationScheduler(
            ComplaintEscalationService complaintEscalationService,
            @Value("${app.escalation.interval-ms:300000}") long intervalMs) {
        if (intervalMs < 100) {
            throw new IllegalArgumentException("app.escalation.interval-ms must be at least 100 milliseconds");
        }
        this.complaintEscalationService = complaintEscalationService;
    }

    @Scheduled(fixedDelayString = "${app.escalation.interval-ms:300000}")
    public void checkOverdueComplaints() {
        complaintEscalationService.escalateOverdueComplaints();
    }
}

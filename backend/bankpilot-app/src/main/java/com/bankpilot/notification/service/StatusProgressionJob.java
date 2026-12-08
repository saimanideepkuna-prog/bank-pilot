package com.bankpilot.notification.service;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.service.LoanApplicationService;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Demo auto-progression: moves SUBMITTED to UNDER_REVIEW to APPROVED to DISBURSED, one step per configured delay.
 * Each step goes through {@link LoanApplicationService#advanceStatus}, which publishes the status event (and so the
 * STATUS_UPDATE notification) and, on disbursal, generates the loan account number and links the loan. This class
 * is intentionally not transactional: every step runs in its own transaction.
 */
@Component
public class StatusProgressionJob {

    private static final Logger log = LoggerFactory.getLogger(StatusProgressionJob.class);
    private static final List<ApplicationStatus> PROGRESSING = List.of(ApplicationStatus.SUBMITTED,
            ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED);

    private final LoanApplicationRepository applicationRepository;
    private final LoanApplicationService applicationService;
    private final long stepDelaySeconds;

    public StatusProgressionJob(LoanApplicationRepository applicationRepository,
            LoanApplicationService applicationService,
            @Value("${bankpilot.status-progression.step-delay-seconds:5}") long stepDelaySeconds) {
        this.applicationRepository = applicationRepository;
        this.applicationService = applicationService;
        this.stepDelaySeconds = stepDelaySeconds;
    }

    @Scheduled(fixedDelayString = "${bankpilot.status-progression.poll-interval-ms:1000}",
            initialDelayString = "${bankpilot.status-progression.poll-interval-ms:1000}")
    public void advanceDueApplications() {
        Instant now = Instant.now();
        for (LoanApplication application : applicationRepository.findByStatusIn(PROGRESSING)) {
            Instant lastChange = application.getUpdatedAt() != null ? application.getUpdatedAt()
                    : application.getCreatedAt();
            if (lastChange.plusSeconds(stepDelaySeconds).isAfter(now)) {
                continue;
            }
            try {
                applicationService.advanceStatus(application.getApplicationId());
            } catch (RuntimeException ex) {
                // Never log applicant data; the id and the exception type are enough to investigate.
                log.warn("Could not advance application {}: {}", application.getApplicationId(),
                        ex.getClass().getSimpleName());
            }
        }
    }
}

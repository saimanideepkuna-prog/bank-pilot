package com.bankpilot.notification.service;

import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.notification.dto.PriorityResultResponse;
import com.bankpilot.notification.dto.SetPriorityRequest;
import com.bankpilot.notification.entity.NotificationType;
import com.bankpilot.notification.entity.PriorityDetail;
import com.bankpilot.notification.exception.InvalidPriorityRequestException;
import com.bankpilot.notification.repository.PriorityDetailRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ApplicationPriorityServiceImpl implements ApplicationPriorityService {

    static final List<String> URGENT_SUGGESTIONS = List.of(
            "Pre-approved top-up of 100000 on your existing loan",
            "Overdraft facility up to 50000");

    private final LoanApplicationRepository applicationRepository;
    private final PriorityDetailRepository detailRepository;
    private final NotificationService notificationService;

    public ApplicationPriorityServiceImpl(LoanApplicationRepository applicationRepository,
            PriorityDetailRepository detailRepository, NotificationService notificationService) {
        this.applicationRepository = applicationRepository;
        this.detailRepository = detailRepository;
        this.notificationService = notificationService;
    }

    @Override
    public PriorityResultResponse setPriority(UUID applicationId, SetPriorityRequest request) {
        // Validate the request before looking the application up.
        if (request.deadline() != null && request.deadline().isBefore(LocalDate.now())) {
            throw new InvalidPriorityRequestException("deadline must be a future date");
        }
        LoanApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(ApplicationNotFoundException::new);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        ApplicationPriority previous = application.getPriority();
        application.setPriority(request.priority());
        application.setUpdatedAt(now);
        applicationRepository.save(application);

        if (request.priority() == ApplicationPriority.URGENT) {
            PriorityDetail detail = detailRepository.findById(applicationId).orElseGet(PriorityDetail::new);
            detail.setApplicationId(applicationId);
            detail.setReason(request.reason());
            detail.setDeadline(request.deadline());
            detail.setUpdatedAt(now);
            detailRepository.save(detail);
            if (previous != ApplicationPriority.URGENT) {
                notificationService.create(application.getProfileId(), NotificationType.URGENT_ALERT,
                        "Urgent application flagged",
                        "Your application has been flagged as urgent and will be processed with priority.",
                        applicationId, null);
            }
            return new PriorityResultResponse(applicationId, ApplicationPriority.URGENT, request.deadline(),
                    URGENT_SUGGESTIONS);
        }
        detailRepository.deleteById(applicationId);
        return new PriorityResultResponse(applicationId, ApplicationPriority.NORMAL, null, List.of());
    }
}

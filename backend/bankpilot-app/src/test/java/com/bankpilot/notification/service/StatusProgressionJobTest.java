package com.bankpilot.notification.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.exception.InvalidStatusTransitionException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.service.LoanApplicationService;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StatusProgressionJobTest {

    @Mock
    private LoanApplicationRepository applicationRepository;
    @Mock
    private LoanApplicationService applicationService;

    private static LoanApplication application(Instant updatedAt, Instant createdAt) {
        LoanApplication application = new LoanApplication();
        application.setApplicationId(UUID.randomUUID());
        application.setStatus(ApplicationStatus.SUBMITTED);
        application.setUpdatedAt(updatedAt);
        application.setCreatedAt(createdAt);
        return application;
    }

    @Test
    void dueApplicationsAreAdvancedAndNotDueOnesAreSkipped() {
        LoanApplication due = application(Instant.now().minusSeconds(30), Instant.now().minusSeconds(60));
        LoanApplication dueByCreation = application(null, Instant.now().minusSeconds(30));
        LoanApplication notDue = application(Instant.now(), Instant.now().minusSeconds(60));
        when(applicationRepository.findByStatusIn(any(Collection.class)))
                .thenReturn(List.of(due, dueByCreation, notDue));

        new StatusProgressionJob(applicationRepository, applicationService, 5).advanceDueApplications();

        verify(applicationService).advanceStatus(due.getApplicationId());
        verify(applicationService).advanceStatus(dueByCreation.getApplicationId());
        verify(applicationService, never()).advanceStatus(notDue.getApplicationId());
    }

    @Test
    void oneFailureDoesNotStopTheOtherApplications() {
        LoanApplication failing = application(Instant.now().minusSeconds(30), Instant.now().minusSeconds(60));
        LoanApplication healthy = application(Instant.now().minusSeconds(30), Instant.now().minusSeconds(60));
        when(applicationRepository.findByStatusIn(any(Collection.class))).thenReturn(List.of(failing, healthy));
        doThrow(new InvalidStatusTransitionException("DISBURSED")).when(applicationService)
                .advanceStatus(failing.getApplicationId());

        new StatusProgressionJob(applicationRepository, applicationService, 5).advanceDueApplications();

        verify(applicationService).advanceStatus(healthy.getApplicationId());
    }
}

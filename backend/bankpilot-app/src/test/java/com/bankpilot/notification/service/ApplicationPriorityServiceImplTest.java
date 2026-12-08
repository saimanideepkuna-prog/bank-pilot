package com.bankpilot.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationPriorityServiceImplTest {

    private static final UUID APPLICATION_ID = UUID.randomUUID();
    private static final UUID PROFILE_ID = UUID.randomUUID();

    @Mock
    private LoanApplicationRepository applicationRepository;
    @Mock
    private PriorityDetailRepository detailRepository;
    @Mock
    private NotificationService notificationService;
    @InjectMocks
    private ApplicationPriorityServiceImpl service;

    private LoanApplication application(ApplicationPriority priority) {
        LoanApplication application = new LoanApplication();
        application.setApplicationId(APPLICATION_ID);
        application.setProfileId(PROFILE_ID);
        application.setPriority(priority);
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));
        return application;
    }

    @Test
    void urgentFlagsTheApplicationAlertsOnceAndOffersSuggestions() {
        LoanApplication application = application(ApplicationPriority.NORMAL);
        when(detailRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());
        LocalDate today = LocalDate.now();

        PriorityResultResponse result = service.setPriority(APPLICATION_ID,
                new SetPriorityRequest(ApplicationPriority.URGENT, "Medical emergency", today));

        assertThat(application.getPriority()).isEqualTo(ApplicationPriority.URGENT);
        assertThat(application.getUpdatedAt()).isNotNull();
        assertThat(result.priority()).isEqualTo(ApplicationPriority.URGENT);
        assertThat(result.deadline()).isEqualTo(today);
        assertThat(result.alternativeSuggestions()).isNotEmpty();
        verify(detailRepository).save(any(PriorityDetail.class));
        verify(notificationService).create(eq(PROFILE_ID), eq(NotificationType.URGENT_ALERT), any(), any(),
                eq(APPLICATION_ID), any());
    }

    @Test
    void repeatingUrgentDoesNotCreateASecondAlert() {
        application(ApplicationPriority.URGENT);
        when(detailRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(new PriorityDetail()));

        PriorityResultResponse result = service.setPriority(APPLICATION_ID,
                new SetPriorityRequest(ApplicationPriority.URGENT, null, null));

        assertThat(result.alternativeSuggestions()).isNotEmpty();
        verifyNoInteractions(notificationService);
    }

    @Test
    void normalResetsPriorityAndRemovesTheDetails() {
        LoanApplication application = application(ApplicationPriority.URGENT);

        PriorityResultResponse result = service.setPriority(APPLICATION_ID,
                new SetPriorityRequest(ApplicationPriority.NORMAL, null, null));

        assertThat(application.getPriority()).isEqualTo(ApplicationPriority.NORMAL);
        assertThat(result.deadline()).isNull();
        assertThat(result.alternativeSuggestions()).isEmpty();
        verify(detailRepository).deleteById(APPLICATION_ID);
        verifyNoInteractions(notificationService);
    }

    @Test
    void pastDeadlineIsRejectedBeforeTheApplicationIsLookedUp() {
        assertThatThrownBy(() -> service.setPriority(APPLICATION_ID, new SetPriorityRequest(
                ApplicationPriority.URGENT, null, LocalDate.now().minusDays(1))))
                .isInstanceOf(InvalidPriorityRequestException.class)
                .hasMessage("deadline must be a future date");
        verifyNoInteractions(applicationRepository);
    }

    @Test
    void unknownApplicationIsNotFound() {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setPriority(APPLICATION_ID,
                new SetPriorityRequest(ApplicationPriority.URGENT, null, null)))
                .isInstanceOf(ApplicationNotFoundException.class);
        verify(applicationRepository, never()).save(any());
    }
}

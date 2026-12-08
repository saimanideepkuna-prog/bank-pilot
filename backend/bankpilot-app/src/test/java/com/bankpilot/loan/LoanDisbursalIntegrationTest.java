package com.bankpilot.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.InvalidStatusTransitionException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.service.LoanApplicationService;
import com.bankpilot.profile.entity.LinkedProductType;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import com.bankpilot.profile.service.ProfileService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Atomicity of the disbursal hook against the real database and transaction manager. */
@SpringBootTest
class LoanDisbursalIntegrationTest {

    @Autowired
    private LoanApplicationService loanApplicationService;
    @Autowired
    private LoanApplicationRepository applicationRepository;
    @MockitoSpyBean
    private ProfileService profileService;

    private UUID newProfile() {
        return profileService.createCustomerProfile("Disbursal Customer", "d-" + UUID.randomUUID() + "@example.com",
                "+910000000002");
    }

    private UUID newApplication(UUID profileId, ApplicationStatus status) {
        LoanApplication application = new LoanApplication();
        application.setProfileId(profileId);
        application.setProductId("PL-001");
        application.setRequestedAmount(new BigDecimal("800000.00"));
        application.setTenureMonths(36);
        application.setStatus(status);
        application.setCreatedAt(Instant.now());
        return applicationRepository.save(application).getApplicationId();
    }

    @Test
    void aFailedProfileLinkRollsBackTheStatusAndTheAccountNumber() {
        UUID profileId = newProfile();
        UUID applicationId = newApplication(profileId, ApplicationStatus.APPROVED);
        doThrow(new ProfileNotFoundException()).when(profileService).linkDisbursedLoan(any(), any(), anyString());

        assertThatThrownBy(() -> loanApplicationService.advanceStatus(applicationId))
                .isInstanceOf(ProfileNotFoundException.class);

        LoanApplication reloaded = applicationRepository.findById(applicationId).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(reloaded.getLoanAccountNumber()).isNull();
        assertThat(profileService.listLinkedProducts(profileId, LinkedProductType.LOAN)).isEmpty();
    }

    @Test
    void aSuccessfulDisbursalPersistsTheNumberAndLinksExactlyOneLoan() {
        UUID profileId = newProfile();
        UUID applicationId = newApplication(profileId, ApplicationStatus.APPROVED);

        LoanApplicationResponse response = loanApplicationService.advanceStatus(applicationId);

        assertThat(response.status()).isEqualTo(ApplicationStatus.DISBURSED);
        LoanApplication reloaded = applicationRepository.findById(applicationId).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ApplicationStatus.DISBURSED);
        assertThat(reloaded.getLoanAccountNumber()).isEqualTo(response.loanAccountNumber()).matches("LN-\\d{4}-\\d{6}");
        var links = profileService.listLinkedProducts(profileId, LinkedProductType.LOAN);
        assertThat(links).hasSize(1);
        assertThat(links.get(0).productNumber()).isEqualTo(response.loanAccountNumber());
        assertThat(links.get(0).applicationId()).isEqualTo(applicationId);
    }

    @Test
    void twoDisbursedApplicationsGetDifferentAccountNumbers() {
        UUID profileId = newProfile();
        UUID first = newApplication(profileId, ApplicationStatus.APPROVED);
        UUID second = newApplication(profileId, ApplicationStatus.APPROVED);

        String firstNumber = loanApplicationService.advanceStatus(first).loanAccountNumber();
        String secondNumber = loanApplicationService.advanceStatus(second).loanAccountNumber();

        assertThat(firstNumber).isNotEqualTo(secondNumber);
        assertThat(profileService.listLinkedProducts(profileId, null)).hasSize(2);
    }

    @Test
    void rejectionAndInvalidTransitionsWorkAgainstThePersistedState() {
        UUID profileId = newProfile();
        UUID underReview = newApplication(profileId, ApplicationStatus.UNDER_REVIEW);
        UUID draft = newApplication(profileId, ApplicationStatus.DRAFT);

        assertThat(loanApplicationService.reject(underReview).status()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(applicationRepository.findById(underReview).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REJECTED);
        assertThatThrownBy(() -> loanApplicationService.advanceStatus(underReview))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThatThrownBy(() -> loanApplicationService.advanceStatus(draft))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThatThrownBy(() -> loanApplicationService.advanceStatus(UUID.randomUUID()))
                .isInstanceOf(ApplicationNotFoundException.class);
        assertThat(profileService.listLinkedProducts(profileId, LinkedProductType.LOAN)).isEmpty();
    }
}

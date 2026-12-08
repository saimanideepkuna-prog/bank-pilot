package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.CreateLoanApplicationRequest;
import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.exception.ApplicationNotDraftException;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.DocumentsMissingException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.exception.InvalidStatusTransitionException;
import com.bankpilot.loan.exception.LoanProductNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import com.bankpilot.loan.repository.LoanProductRepository;
import com.bankpilot.profile.exception.ProfileNotFoundException;
import com.bankpilot.profile.service.ProfileService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class LoanApplicationServiceImplTest {

    private static final UUID APPLICATION_ID = LoanTestData.APPLICATION_ID;
    private static final UUID PROFILE_ID = LoanTestData.PROFILE_ID;

    @Mock
    private LoanApplicationRepository applicationRepository;
    @Mock
    private LoanProductRepository productRepository;
    @Mock
    private LoanDocumentRepository documentRepository;
    @Mock
    private ProfileService profileService;
    @Mock
    private LoanAccountNumberGenerator numberGenerator;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @InjectMocks
    private LoanApplicationServiceImpl service;

    private static CreateLoanApplicationRequest request(String amount) {
        return new CreateLoanApplicationRequest(PROFILE_ID, "PL-001", new BigDecimal(amount), 36,
                "Home renovation");
    }

    private void stubSaveEchoesWithId() {
        when(applicationRepository.save(any(LoanApplication.class))).thenAnswer(invocation -> {
            LoanApplication saved = invocation.getArgument(0);
            if (saved.getApplicationId() == null) {
                saved.setApplicationId(APPLICATION_ID);
            }
            return saved;
        });
    }

    private static LoanApplication application(ApplicationStatus status, DocumentType... required) {
        LoanApplication application = new LoanApplication();
        application.setApplicationId(APPLICATION_ID);
        application.setProfileId(PROFILE_ID);
        application.setProductId("PL-001");
        application.setRequestedAmount(new BigDecimal("800000.00"));
        application.setTenureMonths(36);
        application.setStatus(status);
        application.setRequiredDocuments(new ArrayList<>(List.of(required)));
        application.setCreatedAt(Instant.parse("2026-12-07T10:20:00Z"));
        return application;
    }

    private void stubFind(LoanApplication application) {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));
    }

    // ---- createApplication ----

    @Test
    void createsADraftWithTheProductDocumentsCopiedAndNormalPriority() {
        when(productRepository.findById("PL-001")).thenReturn(Optional.of(LoanTestData.personalLoan()));
        stubSaveEchoesWithId();

        LoanApplicationResponse response = service.createApplication(request("800000"));

        assertThat(response.applicationId()).isEqualTo(APPLICATION_ID);
        assertThat(response.profileId()).isEqualTo(PROFILE_ID);
        assertThat(response.productId()).isEqualTo("PL-001");
        assertThat(response.requestedAmount()).isEqualByComparingTo("800000");
        assertThat(response.tenureMonths()).isEqualTo(36);
        assertThat(response.purpose()).isEqualTo("Home renovation");
        assertThat(response.status()).isEqualTo(ApplicationStatus.DRAFT);
        assertThat(response.loanAccountNumber()).isNull();
        assertThat(response.requiredDocuments()).containsExactlyElementsOf(LoanTestData.PERSONAL_DOCUMENTS);
        assertThat(response.createdAt()).isNotNull().isBeforeOrEqualTo(Instant.now());
        verify(profileService).getProfile(PROFILE_ID);
    }

    @Test
    void savedEntityStartsAsDraftNormalAndWithoutAnAccountNumber() {
        var product = LoanTestData.personalLoan();
        when(productRepository.findById("PL-001")).thenReturn(Optional.of(product));
        stubSaveEchoesWithId();

        service.createApplication(request("800000"));

        org.mockito.ArgumentCaptor<LoanApplication> captor = org.mockito.ArgumentCaptor
                .forClass(LoanApplication.class);
        verify(applicationRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ApplicationStatus.DRAFT);
        assertThat(captor.getValue().getPriority()).isEqualTo(ApplicationPriority.NORMAL);
        assertThat(captor.getValue().getLoanAccountNumber()).isNull();
        assertThat(captor.getValue().getRequiredDocuments()).isNotSameAs(product.getRequiredDocuments())
                .containsExactlyElementsOf(product.getRequiredDocuments());
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"50000", "2000000", "50000.00", "1999999.99"})
    void amountsWithinTheProductRangeAreAccepted(String amount) {
        when(productRepository.findById("PL-001")).thenReturn(Optional.of(LoanTestData.personalLoan()));
        stubSaveEchoesWithId();

        assertThat(service.createApplication(request(amount)).status()).isEqualTo(ApplicationStatus.DRAFT);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"49999.99", "2000000.01", "1"})
    void amountsOutsideTheProductRangeAreRejectedAndNothingIsSaved(String amount) {
        when(productRepository.findById("PL-001")).thenReturn(Optional.of(LoanTestData.personalLoan()));

        assertThatThrownBy(() -> service.createApplication(request(amount)))
                .isInstanceOf(InvalidLoanRequestException.class)
                .hasMessage("requestedAmount must be between 50000 and 2000000");

        verify(applicationRepository, never()).save(any());
    }

    @Test
    void unknownProfileFailsBeforeAnyProductLookupOrSave() {
        when(profileService.getProfile(PROFILE_ID)).thenThrow(new ProfileNotFoundException());

        assertThatThrownBy(() -> service.createApplication(request("800000")))
                .isInstanceOf(ProfileNotFoundException.class);

        verifyNoInteractions(productRepository);
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void unknownProductFailsWithNotFoundAndNothingIsSaved() {
        when(productRepository.findById("PL-001")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createApplication(request("800000")))
                .isInstanceOf(LoanProductNotFoundException.class)
                .hasMessage("Product not found");

        verify(applicationRepository, never()).save(any());
    }

    // ---- submit ----

    @Test
    void submitMovesADraftWithAllDocumentsToSubmitted() {
        stubFind(application(ApplicationStatus.DRAFT, DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF));
        when(documentRepository.findDistinctDocumentTypesByApplicationId(APPLICATION_ID))
                .thenReturn(List.of(DocumentType.ADDRESS_PROOF, DocumentType.ID_PROOF));
        stubSaveEchoesWithId();

        LoanApplicationResponse response = service.submit(APPLICATION_ID);

        assertThat(response.status()).isEqualTo(ApplicationStatus.SUBMITTED);
    }

    @Test
    void submitListsExactlyTheOneMissingType() {
        stubFind(application(ApplicationStatus.DRAFT, DocumentType.ID_PROOF, DocumentType.ADDRESS_PROOF));
        when(documentRepository.findDistinctDocumentTypesByApplicationId(APPLICATION_ID))
                .thenReturn(List.of(DocumentType.ID_PROOF));

        assertThatThrownBy(() -> service.submit(APPLICATION_ID))
                .isInstanceOf(DocumentsMissingException.class)
                .hasMessage("Missing documents - ADDRESS_PROOF");

        verify(applicationRepository, never()).save(any());
    }

    @Test
    void submitWithNoDocumentsListsAllRequiredTypesCommaSeparatedInEnumOrder() {
        stubFind(application(ApplicationStatus.DRAFT, DocumentType.BANK_STATEMENT, DocumentType.SALARY_SLIP,
                DocumentType.ADDRESS_PROOF, DocumentType.ID_PROOF));
        when(documentRepository.findDistinctDocumentTypesByApplicationId(APPLICATION_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.submit(APPLICATION_ID))
                .isInstanceOf(DocumentsMissingException.class)
                .hasMessage("Missing documents - ID_PROOF, ADDRESS_PROOF, SALARY_SLIP, BANK_STATEMENT");
    }

    @Test
    void anExtraOtherDocumentDoesNotSatisfyARequiredType() {
        stubFind(application(ApplicationStatus.DRAFT, DocumentType.ID_PROOF, DocumentType.SALARY_SLIP));
        when(documentRepository.findDistinctDocumentTypesByApplicationId(APPLICATION_ID))
                .thenReturn(List.of(DocumentType.ID_PROOF, DocumentType.OTHER, DocumentType.BANK_STATEMENT));

        assertThatThrownBy(() -> service.submit(APPLICATION_ID))
                .isInstanceOf(DocumentsMissingException.class)
                .hasMessage("Missing documents - SALARY_SLIP");
    }

    @Test
    void aProductWithoutRequiredDocumentsSubmitsStraightAway() {
        stubFind(application(ApplicationStatus.DRAFT));
        when(documentRepository.findDistinctDocumentTypesByApplicationId(APPLICATION_ID)).thenReturn(List.of());
        stubSaveEchoesWithId();

        assertThat(service.submit(APPLICATION_ID).status()).isEqualTo(ApplicationStatus.SUBMITTED);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = "DRAFT", mode = EnumSource.Mode.EXCLUDE)
    void submitOfANonDraftApplicationFailsAndLeavesTheStatusUnchanged(ApplicationStatus status) {
        LoanApplication application = application(status, DocumentType.ID_PROOF);
        stubFind(application);

        assertThatThrownBy(() -> service.submit(APPLICATION_ID))
                .isInstanceOf(ApplicationNotDraftException.class)
                .hasMessage("Application is not in DRAFT");

        assertThat(application.getStatus()).isEqualTo(status);
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(documentRepository);
    }

    @Test
    void submitOfAnUnknownApplicationIsNotFound() {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(APPLICATION_ID)).isInstanceOf(ApplicationNotFoundException.class)
                .hasMessage("Application not found");
    }

    // ---- advanceStatus ----

    @Test
    void advancesStepByStepAndOnlyDisbursalSetsTheAccountNumberAndLinksTheLoan() {
        LoanApplication application = application(ApplicationStatus.SUBMITTED);
        stubFind(application);
        stubSaveEchoesWithId();
        when(numberGenerator.generate()).thenReturn("LN-2026-123456");
        when(applicationRepository.existsByLoanAccountNumber("LN-2026-123456")).thenReturn(false);

        LoanApplicationResponse review = service.advanceStatus(APPLICATION_ID);
        assertThat(review.status()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(review.loanAccountNumber()).isNull();

        LoanApplicationResponse approved = service.advanceStatus(APPLICATION_ID);
        assertThat(approved.status()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(approved.loanAccountNumber()).isNull();
        verifyNoInteractions(numberGenerator);
        verify(profileService, never()).linkDisbursedLoan(any(), any(), anyString());

        LoanApplicationResponse disbursed = service.advanceStatus(APPLICATION_ID);
        assertThat(disbursed.status()).isEqualTo(ApplicationStatus.DISBURSED);
        assertThat(disbursed.loanAccountNumber()).isEqualTo("LN-2026-123456");
        verify(profileService).linkDisbursedLoan(PROFILE_ID, APPLICATION_ID, "LN-2026-123456");
    }

    @Test
    void aCollidingAccountNumberIsRetriedUntilAFreeOneIsFound() {
        stubFind(application(ApplicationStatus.APPROVED));
        stubSaveEchoesWithId();
        when(numberGenerator.generate()).thenReturn("LN-2026-000001", "LN-2026-000002");
        when(applicationRepository.existsByLoanAccountNumber("LN-2026-000001")).thenReturn(true);
        when(applicationRepository.existsByLoanAccountNumber("LN-2026-000002")).thenReturn(false);

        LoanApplicationResponse response = service.advanceStatus(APPLICATION_ID);

        assertThat(response.loanAccountNumber()).isEqualTo("LN-2026-000002");
        verify(profileService).linkDisbursedLoan(PROFILE_ID, APPLICATION_ID, "LN-2026-000002");
    }

    @Test
    void givesUpWhenEveryGeneratedAccountNumberCollides() {
        stubFind(application(ApplicationStatus.APPROVED));
        when(numberGenerator.generate()).thenReturn("LN-2026-000001");
        when(applicationRepository.existsByLoanAccountNumber("LN-2026-000001")).thenReturn(true);

        assertThatThrownBy(() -> service.advanceStatus(APPLICATION_ID)).isInstanceOf(IllegalStateException.class);

        verify(profileService, never()).linkDisbursedLoan(any(), any(), anyString());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void aLinkFailurePropagatesSoTheTransactionRollsBack() {
        stubFind(application(ApplicationStatus.APPROVED));
        stubSaveEchoesWithId();
        when(numberGenerator.generate()).thenReturn("LN-2026-000003");
        when(applicationRepository.existsByLoanAccountNumber("LN-2026-000003")).thenReturn(false);
        when(profileService.linkDisbursedLoan(eq(PROFILE_ID), eq(APPLICATION_ID), anyString()))
                .thenThrow(new ProfileNotFoundException());

        assertThatThrownBy(() -> service.advanceStatus(APPLICATION_ID))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"DRAFT", "REJECTED", "DISBURSED"})
    void advancingFromAStatusWithNoNextStepIsAConflict(ApplicationStatus status) {
        LoanApplication application = application(status);
        stubFind(application);

        assertThatThrownBy(() -> service.advanceStatus(APPLICATION_ID))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("Cannot advance application from " + status);

        assertThat(application.getStatus()).isEqualTo(status);
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(profileService);
    }

    @Test
    void advancingAnUnknownApplicationIsNotFound() {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.advanceStatus(APPLICATION_ID))
                .isInstanceOf(ApplicationNotFoundException.class);
    }

    // ---- reject ----

    @Test
    void rejectMovesAnUnderReviewApplicationToRejected() {
        stubFind(application(ApplicationStatus.UNDER_REVIEW));
        stubSaveEchoesWithId();

        LoanApplicationResponse response = service.reject(APPLICATION_ID);

        assertThat(response.status()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(response.loanAccountNumber()).isNull();
        verifyNoInteractions(profileService);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = "UNDER_REVIEW", mode = EnumSource.Mode.EXCLUDE)
    void rejectFromAnyOtherStatusIsAConflict(ApplicationStatus status) {
        stubFind(application(status));

        assertThatThrownBy(() -> service.reject(APPLICATION_ID))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessage("Cannot move application from " + status + " to REJECTED");

        verify(applicationRepository, never()).save(any());
    }

    @Test
    void rejectOfAnUnknownApplicationIsNotFound() {
        when(applicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reject(APPLICATION_ID)).isInstanceOf(ApplicationNotFoundException.class);
    }
}

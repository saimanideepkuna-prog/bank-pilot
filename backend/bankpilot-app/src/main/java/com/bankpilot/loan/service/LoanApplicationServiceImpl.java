package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.CreateLoanApplicationRequest;
import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.entity.ApplicationPriority;
import com.bankpilot.loan.entity.ApplicationStatus;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanApplication;
import com.bankpilot.loan.entity.LoanProduct;
import com.bankpilot.loan.exception.ApplicationNotDraftException;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.DocumentsMissingException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.exception.InvalidStatusTransitionException;
import com.bankpilot.loan.exception.LoanProductNotFoundException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import com.bankpilot.loan.repository.LoanProductRepository;
import com.bankpilot.profile.service.ProfileService;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LoanApplicationServiceImpl implements LoanApplicationService {

    static final int MAX_ACCOUNT_NUMBER_ATTEMPTS = 10;

    private final LoanApplicationRepository applicationRepository;
    private final LoanProductRepository productRepository;
    private final LoanDocumentRepository documentRepository;
    private final ProfileService profileService;
    private final LoanAccountNumberGenerator accountNumberGenerator;

    public LoanApplicationServiceImpl(LoanApplicationRepository applicationRepository,
            LoanProductRepository productRepository, LoanDocumentRepository documentRepository,
            ProfileService profileService, LoanAccountNumberGenerator accountNumberGenerator) {
        this.applicationRepository = applicationRepository;
        this.productRepository = productRepository;
        this.documentRepository = documentRepository;
        this.profileService = profileService;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    @Override
    public LoanApplicationResponse createApplication(CreateLoanApplicationRequest request) {
        // Throws ProfileNotFoundException (404) when the profile does not exist.
        profileService.getProfile(request.profileId());
        LoanProduct product = productRepository.findById(request.productId())
                .orElseThrow(LoanProductNotFoundException::new);
        if (request.requestedAmount().compareTo(product.getMinAmount()) < 0
                || request.requestedAmount().compareTo(product.getMaxAmount()) > 0) {
            throw new InvalidLoanRequestException("requestedAmount must be between "
                    + product.getMinAmount().stripTrailingZeros().toPlainString() + " and "
                    + product.getMaxAmount().stripTrailingZeros().toPlainString());
        }

        LoanApplication application = new LoanApplication();
        application.setProfileId(request.profileId());
        application.setProductId(product.getProductId());
        application.setRequestedAmount(request.requestedAmount().setScale(2, RoundingMode.HALF_UP));
        application.setTenureMonths(request.tenureMonths());
        application.setPurpose(request.purpose());
        application.setStatus(ApplicationStatus.DRAFT);
        application.setPriority(ApplicationPriority.NORMAL);
        application.setRequiredDocuments(new ArrayList<>(product.getRequiredDocuments()));
        application.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        return toResponse(applicationRepository.save(application));
    }

    @Override
    public LoanApplicationResponse submit(UUID applicationId) {
        LoanApplication application = find(applicationId);
        if (application.getStatus() != ApplicationStatus.DRAFT) {
            throw new ApplicationNotDraftException();
        }
        Set<DocumentType> uploaded = new HashSet<>(
                documentRepository.findDistinctDocumentTypesByApplicationId(applicationId));
        List<String> missing = application.getRequiredDocuments().stream()
                .filter(type -> !uploaded.contains(type))
                .sorted()
                .map(DocumentType::name)
                .toList();
        if (!missing.isEmpty()) {
            throw new DocumentsMissingException(missing);
        }
        application.setStatus(ApplicationStatus.SUBMITTED);
        return toResponse(applicationRepository.save(application));
    }

    @Override
    public LoanApplicationResponse advanceStatus(UUID applicationId) {
        LoanApplication application = find(applicationId);
        ApplicationStatus next = switch (application.getStatus()) {
            case SUBMITTED -> ApplicationStatus.UNDER_REVIEW;
            case UNDER_REVIEW -> ApplicationStatus.APPROVED;
            case APPROVED -> ApplicationStatus.DISBURSED;
            default -> throw new InvalidStatusTransitionException(application.getStatus().name());
        };
        application.setStatus(next);
        if (next == ApplicationStatus.DISBURSED) {
            application.setLoanAccountNumber(newUniqueAccountNumber());
        }
        LoanApplication saved = applicationRepository.save(application);
        if (next == ApplicationStatus.DISBURSED) {
            // Same transaction: if linking fails the status and account number are rolled back.
            profileService.linkDisbursedLoan(saved.getProfileId(), saved.getApplicationId(),
                    saved.getLoanAccountNumber());
        }
        return toResponse(saved);
    }

    @Override
    public LoanApplicationResponse reject(UUID applicationId) {
        LoanApplication application = find(applicationId);
        if (application.getStatus() != ApplicationStatus.UNDER_REVIEW) {
            throw new InvalidStatusTransitionException(application.getStatus().name(),
                    ApplicationStatus.REJECTED.name());
        }
        application.setStatus(ApplicationStatus.REJECTED);
        return toResponse(applicationRepository.save(application));
    }

    private LoanApplication find(UUID applicationId) {
        return applicationRepository.findById(applicationId).orElseThrow(ApplicationNotFoundException::new);
    }

    private String newUniqueAccountNumber() {
        for (int attempt = 0; attempt < MAX_ACCOUNT_NUMBER_ATTEMPTS; attempt++) {
            String candidate = accountNumberGenerator.generate();
            if (!applicationRepository.existsByLoanAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique loan account number");
    }

    private static LoanApplicationResponse toResponse(LoanApplication application) {
        return new LoanApplicationResponse(application.getApplicationId(), application.getProfileId(),
                application.getProductId(), application.getRequestedAmount(), application.getTenureMonths(),
                application.getPurpose(), application.getStatus(), application.getLoanAccountNumber(),
                List.copyOf(application.getRequiredDocuments()), application.getCreatedAt());
    }
}

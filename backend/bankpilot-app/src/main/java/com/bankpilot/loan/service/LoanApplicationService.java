package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.CreateLoanApplicationRequest;
import com.bankpilot.loan.dto.LoanApplicationResponse;
import java.util.UUID;

public interface LoanApplicationService {

    /** Creates a DRAFT application for an existing profile and product. */
    LoanApplicationResponse createApplication(CreateLoanApplicationRequest request);

    /** Moves a DRAFT application to SUBMITTED once every required document type has been uploaded. */
    LoanApplicationResponse submit(UUID applicationId);

    /**
     * Service-level hook (no HTTP endpoint): moves the application one step along SUBMITTED, UNDER_REVIEW,
     * APPROVED, DISBURSED. On DISBURSED a unique loan account number is set and the loan is linked to the
     * customer profile in the same transaction.
     */
    LoanApplicationResponse advanceStatus(UUID applicationId);

    /** Service-level hook (no HTTP endpoint): rejects an application that is UNDER_REVIEW. */
    LoanApplicationResponse reject(UUID applicationId);
}

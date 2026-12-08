package com.bankpilot.loan.repository;

import com.bankpilot.loan.entity.LoanApplication;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, UUID> {

    boolean existsByLoanAccountNumber(String loanAccountNumber);
}

package com.bankpilot.loan.service;

public interface LoanAccountNumberGenerator {

    /** Produces a candidate loan account number in the form LN-yyyy-nnnnnn; uniqueness is checked by the caller. */
    String generate();
}

package com.bankpilot.loan.controller;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.entity.UserType;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import com.bankpilot.loan.LoanTestData;
import java.util.UUID;

/** Shared API key stubbing for the loan {@code @WebMvcTest} classes (the key filter needs an AuthService bean). */
final class LoanControllerTestSupport {

    static final String KEY = "bp_valid";
    static final String INVALID_KEY = "bp_invalid";

    private LoanControllerTestSupport() {
    }

    static void stubApiKeys(AuthService authService) {
        when(authService.resolveApiKey(KEY)).thenReturn(new UserResponse(UUID.randomUUID(), UserType.CUSTOMER,
                "priya.sharma", "Priya Sharma", "priya.sharma@example.com", "+919876543210", null,
                LoanTestData.PROFILE_ID));
        when(authService.resolveApiKey(isNull())).thenThrow(new UnauthorizedException());
        when(authService.resolveApiKey(INVALID_KEY)).thenThrow(new UnauthorizedException());
    }
}

package com.bankpilot.auth.security;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only stand-in exposing every path/method of contracts 03-04, whose real controllers do not exist yet.
 * Contracts 01 (customer profile) and 02 (loan application) are implemented by real controllers and are
 * deliberately not stubbed.
 */
@TestComponent
@RestController
class ContractStubController {

    // 03 notification and status (the loan status and priority paths belong to KAN-7)
    @GetMapping("/loan-applications/{applicationId}/status")
    String getStatus() {
        return "ok";
    }

    @PutMapping("/loan-applications/{applicationId}/priority")
    String updatePriority() {
        return "ok";
    }

    @GetMapping("/profiles/{profileId}/notifications")
    String listNotifications() {
        return "ok";
    }

    @PutMapping("/notifications/{notificationId}/read")
    String markRead() {
        return "ok";
    }

    // 04 officer booking
    @GetMapping("/branches")
    String listBranches() {
        return "ok";
    }

    @GetMapping("/officers")
    String listOfficers() {
        return "ok";
    }

    @PostMapping("/bookings")
    String createBooking() {
        return "ok";
    }

    @PostMapping("/feedback")
    String submitFeedback() {
        return "ok";
    }
}

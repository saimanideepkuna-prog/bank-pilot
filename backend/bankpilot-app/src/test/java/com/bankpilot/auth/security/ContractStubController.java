package com.bankpilot.auth.security;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only stand-in exposing every path/method of contracts 01-04, whose real controllers do not exist yet. */
@TestComponent
@RestController
class ContractStubController {

    // 01 customer profile
    @PostMapping("/profiles")
    String createProfile() {
        return "ok";
    }

    @GetMapping("/profiles/{profileId}")
    String getProfile() {
        return "ok";
    }

    @GetMapping("/profiles/{profileId}/linked-products")
    String listLinkedProducts() {
        return "ok";
    }

    @PostMapping("/profiles/{profileId}/linked-products")
    String linkProduct() {
        return "ok";
    }

    // 02 loan application
    @GetMapping("/loan-products")
    String listLoanProducts() {
        return "ok";
    }

    @PostMapping("/loan-needs/analyze")
    String analyzeLoanNeeds() {
        return "ok";
    }

    @PostMapping("/loan-applications")
    String createApplication() {
        return "ok";
    }

    @PostMapping("/loan-applications/{applicationId}/submit")
    String submitApplication() {
        return "ok";
    }

    @PostMapping("/loan-applications/{applicationId}/documents")
    String uploadDocument() {
        return "ok";
    }

    // 03 notification and status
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

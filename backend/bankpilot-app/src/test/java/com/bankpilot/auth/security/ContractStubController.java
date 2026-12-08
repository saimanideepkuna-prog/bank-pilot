package com.bankpilot.auth.security;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only stand-in exposing every path/method of contract 04 (officer booking), whose real controllers do not
 * exist yet. Contracts 01 (customer profile), 02 (loan application) and 03 (notifications and status) are
 * implemented by real controllers and are deliberately not stubbed.
 */
@TestComponent
@RestController
class ContractStubController {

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

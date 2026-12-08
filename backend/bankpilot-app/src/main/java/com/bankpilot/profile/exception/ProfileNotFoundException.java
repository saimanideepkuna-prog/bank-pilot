package com.bankpilot.profile.exception;

/** Raised when a customer profile id does not exist; mapped to HTTP 404 by the global exception handler. */
public class ProfileNotFoundException extends RuntimeException {

    public ProfileNotFoundException() {
        super("Profile not found");
    }
}

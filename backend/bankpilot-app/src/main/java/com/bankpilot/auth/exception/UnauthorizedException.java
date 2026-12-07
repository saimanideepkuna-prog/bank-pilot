package com.bankpilot.auth.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends AuthException {

    public UnauthorizedException() {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing or invalid API key");
    }
}

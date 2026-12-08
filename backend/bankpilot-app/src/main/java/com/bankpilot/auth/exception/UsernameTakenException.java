package com.bankpilot.auth.exception;

import org.springframework.http.HttpStatus;

public class UsernameTakenException extends AuthException {

    public UsernameTakenException() {
        super(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Username already exists");
    }
}

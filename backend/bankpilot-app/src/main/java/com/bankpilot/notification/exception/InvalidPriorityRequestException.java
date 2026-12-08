package com.bankpilot.notification.exception;

import org.springframework.http.HttpStatus;

public class InvalidPriorityRequestException extends NotificationException {

    public InvalidPriorityRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message);
    }
}

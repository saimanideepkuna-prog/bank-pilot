package com.bankpilot.notification.exception;

import org.springframework.http.HttpStatus;

public class NotificationNotFoundException extends NotificationException {

    public NotificationNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Notification not found");
    }
}

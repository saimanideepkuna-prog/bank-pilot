package com.bankpilot.notification.service;

import com.bankpilot.notification.repository.NotificationRepository;
import org.springframework.stereotype.Component;

/** Strictly increasing sequence used to order notifications created within the same instant (single instance). */
@Component
public class NotificationSequence {

    private final NotificationRepository repository;
    private long current = -1;

    public NotificationSequence(NotificationRepository repository) {
        this.repository = repository;
    }

    public synchronized long next() {
        if (current < 0) {
            current = repository.findMaxSeq();
        }
        current++;
        return current;
    }
}

package com.bankpilot.loan.event;

import java.util.UUID;

/** Published inside the transaction that stores an uploaded document. */
public record DocumentUploadedEvent(UUID applicationId) {
}

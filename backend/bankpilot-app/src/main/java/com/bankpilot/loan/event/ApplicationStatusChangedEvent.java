package com.bankpilot.loan.event;

import com.bankpilot.loan.entity.ApplicationStatus;
import java.util.UUID;

/** Published inside the transaction that changes the status of a loan application. */
public record ApplicationStatusChangedEvent(UUID applicationId, UUID profileId, ApplicationStatus newStatus) {
}

package com.bankpilot.notification.service;

import com.bankpilot.notification.dto.ApplicationStatusResponse;
import java.util.UUID;

public interface ApplicationStatusService {

    /** Status, document validation results, pending items and next step of an application. */
    ApplicationStatusResponse getStatus(UUID applicationId);
}

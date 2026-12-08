package com.bankpilot.notification.service;

import com.bankpilot.notification.dto.PriorityResultResponse;
import com.bankpilot.notification.dto.SetPriorityRequest;
import java.util.UUID;

public interface ApplicationPriorityService {

    /** Flags or unflags an application as urgent; urgent applications get an alert and suggestions. */
    PriorityResultResponse setPriority(UUID applicationId, SetPriorityRequest request);
}

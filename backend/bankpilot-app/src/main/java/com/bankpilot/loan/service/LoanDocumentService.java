package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.DocumentResponse;
import com.bankpilot.loan.entity.DocumentType;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface LoanDocumentService {

    /** Records an uploaded document against an application with validation status PENDING. */
    DocumentResponse upload(UUID applicationId, DocumentType documentType, MultipartFile file);
}

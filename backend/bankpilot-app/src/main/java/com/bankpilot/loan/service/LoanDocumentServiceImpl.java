package com.bankpilot.loan.service;

import com.bankpilot.loan.dto.DocumentResponse;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanDocument;
import com.bankpilot.loan.entity.ValidationStatus;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.event.DocumentUploadedEvent;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Stores document metadata only; the uploaded bytes are never persisted and neither content nor file name is
 * logged. The uploaded document is stored as PENDING; the status API computes the validation result on read
 * through the {@link DocumentValidator}.
 */
@Service
@Transactional
public class LoanDocumentServiceImpl implements LoanDocumentService {

    static final int MAX_FILE_NAME_LENGTH = 255;
    static final String DEFAULT_FILE_NAME = "document";
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cntrl}");

    private final LoanDocumentRepository documentRepository;
    private final LoanApplicationRepository applicationRepository;
    private final DocumentValidator documentValidator;
    private final ApplicationEventPublisher eventPublisher;

    public LoanDocumentServiceImpl(LoanDocumentRepository documentRepository,
            LoanApplicationRepository applicationRepository, DocumentValidator documentValidator,
            ApplicationEventPublisher eventPublisher) {
        this.documentRepository = documentRepository;
        this.applicationRepository = applicationRepository;
        this.documentValidator = documentValidator;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public DocumentResponse upload(UUID applicationId, DocumentType documentType, MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidLoanRequestException("file is mandatory");
        }
        if (!applicationRepository.existsById(applicationId)) {
            throw new ApplicationNotFoundException();
        }

        String fileName = sanitizeFileName(file.getOriginalFilename());
        // Extension point: the result is deliberately not applied here; uploads always start as PENDING.
        documentValidator.validate(documentType, fileName, file.getSize());

        LoanDocument document = new LoanDocument();
        document.setApplicationId(applicationId);
        document.setDocumentType(documentType);
        document.setFileName(fileName);
        document.setContentType(truncate(file.getContentType()));
        document.setSizeBytes(file.getSize());
        document.setValidationStatus(ValidationStatus.PENDING);
        document.setIssues(new ArrayList<>());
        document.setUploadedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        LoanDocument saved = documentRepository.save(document);
        eventPublisher.publishEvent(new DocumentUploadedEvent(applicationId));
        return new DocumentResponse(saved.getDocumentId(), saved.getApplicationId(), saved.getDocumentType(),
                saved.getFileName(), saved.getValidationStatus(), saved.getUploadedAt());
    }

    /** Keeps only the base name, drops control characters, and caps the length. */
    static String sanitizeFileName(String original) {
        if (original == null) {
            return DEFAULT_FILE_NAME;
        }
        String name = CONTROL_CHARACTERS.matcher(original).replaceAll("");
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1).trim();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            return DEFAULT_FILE_NAME;
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(0, MAX_FILE_NAME_LENGTH) : name;
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > MAX_FILE_NAME_LENGTH ? value.substring(0, MAX_FILE_NAME_LENGTH) : value;
    }
}

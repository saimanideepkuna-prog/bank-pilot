package com.bankpilot.loan.exception;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Raised on submit when required document types have not been uploaded (HTTP 409). */
public class DocumentsMissingException extends LoanException {

    public DocumentsMissingException(List<String> missingDocumentTypes) {
        super(HttpStatus.CONFLICT, "DOCUMENTS_MISSING",
                "Missing documents - " + String.join(", ", missingDocumentTypes));
    }
}

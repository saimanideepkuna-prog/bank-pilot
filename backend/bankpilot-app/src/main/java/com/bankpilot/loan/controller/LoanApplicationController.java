package com.bankpilot.loan.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.loan.dto.CreateLoanApplicationRequest;
import com.bankpilot.loan.dto.DocumentResponse;
import com.bankpilot.loan.dto.LoanApplicationResponse;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.service.LoanApplicationService;
import com.bankpilot.loan.service.LoanDocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/loan-applications")
public class LoanApplicationController {

    private final LoanApplicationService applicationService;
    private final LoanDocumentService documentService;

    public LoanApplicationController(LoanApplicationService applicationService,
            LoanDocumentService documentService) {
        this.applicationService = applicationService;
        this.documentService = documentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = "Loan Applications")
    @Operation(operationId = "createLoanApplication", summary = "Create a loan application",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Creates a draft application, typically pre-filled from the need analysis.")
    @ApiResponse(responseCode = "201", description = "Application created",
            content = @Content(schema = @Schema(implementation = LoanApplicationResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Profile or product not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public LoanApplicationResponse createLoanApplication(@Valid @RequestBody CreateLoanApplicationRequest request) {
        return applicationService.createApplication(request);
    }

    @PostMapping("/{applicationId}/submit")
    @Tag(name = "Loan Applications")
    @Operation(operationId = "submitLoanApplication", summary = "Submit a draft application for review",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Moves status from DRAFT to SUBMITTED. Fails if required documents are not uploaded. "
                    + "Track progress with the status API.")
    @ApiResponse(responseCode = "200", description = "Application submitted",
            content = @Content(schema = @Schema(implementation = LoanApplicationResponse.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Application is not in DRAFT or required documents are missing",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public LoanApplicationResponse submitLoanApplication(@PathVariable UUID applicationId) {
        return applicationService.submit(applicationId);
    }

    @PostMapping(value = "/{applicationId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Tag(name = "Loan Applications")
    @Operation(operationId = "uploadDocument", summary = "Upload a document for an application",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Upload salary slip, bank statement, ID proof, etc. Validation result is available via "
                    + "the status API.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(requiredProperties = {"documentType", "file"}),
                            schemaProperties = {
                                    @SchemaProperty(name = "documentType",
                                            schema = @Schema(implementation = DocumentType.class)),
                                    @SchemaProperty(name = "file",
                                            schema = @Schema(type = "string", format = "binary"))})))
    @ApiResponse(responseCode = "201", description = "Document uploaded",
            content = @Content(schema = @Schema(implementation = DocumentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Resource not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public DocumentResponse uploadDocument(@PathVariable UUID applicationId,
            @Parameter(hidden = true) @RequestParam DocumentType documentType,
            @Parameter(hidden = true) @RequestParam MultipartFile file) {
        return documentService.upload(applicationId, documentType, file);
    }
}

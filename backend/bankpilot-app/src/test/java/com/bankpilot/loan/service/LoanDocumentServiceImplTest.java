package com.bankpilot.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bankpilot.loan.LoanTestData;
import com.bankpilot.loan.dto.DocumentResponse;
import com.bankpilot.loan.entity.DocumentType;
import com.bankpilot.loan.entity.LoanDocument;
import com.bankpilot.loan.entity.ValidationStatus;
import com.bankpilot.loan.exception.ApplicationNotFoundException;
import com.bankpilot.loan.exception.InvalidLoanRequestException;
import com.bankpilot.loan.repository.LoanApplicationRepository;
import com.bankpilot.loan.repository.LoanDocumentRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class LoanDocumentServiceImplTest {

    private static final UUID APPLICATION_ID = LoanTestData.APPLICATION_ID;

    @Mock
    private LoanDocumentRepository documentRepository;
    @Mock
    private LoanApplicationRepository applicationRepository;
    @Spy
    private DocumentValidator documentValidator = new MockDocumentValidator();
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @InjectMocks
    private LoanDocumentServiceImpl service;

    @BeforeEach
    void stubSave() {
        org.mockito.Mockito.lenient().when(documentRepository.save(any(LoanDocument.class)))
                .thenAnswer(invocation -> {
                    LoanDocument saved = invocation.getArgument(0);
                    saved.setDocumentId(LoanTestData.DOCUMENT_ID);
                    return saved;
                });
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "application/pdf", content);
    }

    private static MockMultipartFile file(String name) {
        return file(name, "secret salary content".getBytes(StandardCharsets.UTF_8));
    }

    private LoanDocument savedDocument() {
        ArgumentCaptor<LoanDocument> captor = ArgumentCaptor.forClass(LoanDocument.class);
        verify(documentRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void uploadReturnsAPendingDocumentWithGeneratedIdAndMetadataOnly() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        DocumentResponse response = service.upload(APPLICATION_ID, DocumentType.SALARY_SLIP,
                file("salary-nov-2026.pdf"));

        assertThat(response.documentId()).isEqualTo(LoanTestData.DOCUMENT_ID);
        assertThat(response.applicationId()).isEqualTo(APPLICATION_ID);
        assertThat(response.documentType()).isEqualTo(DocumentType.SALARY_SLIP);
        assertThat(response.fileName()).isEqualTo("salary-nov-2026.pdf");
        assertThat(response.validationStatus()).isEqualTo(ValidationStatus.PENDING);
        assertThat(response.uploadedAt()).isNotNull().isBeforeOrEqualTo(Instant.now());
        LoanDocument saved = savedDocument();
        assertThat(saved.getContentType()).isEqualTo("application/pdf");
        assertThat(saved.getSizeBytes()).isEqualTo("secret salary content".length());
        assertThat(saved.getIssues()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(DocumentType.class)
    void everyDocumentTypeIsAccepted(DocumentType type) {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        assertThat(service.upload(APPLICATION_ID, type, file("a.pdf")).documentType()).isEqualTo(type);
    }

    @Test
    void theValidatorIsConsultedButItsResultDoesNotChangeTheUploadStatus() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        DocumentResponse response = service.upload(APPLICATION_ID, DocumentType.SALARY_SLIP,
                file("salary-mismatch.pdf"));

        verify(documentValidator).validate(DocumentType.SALARY_SLIP, "salary-mismatch.pdf",
                "secret salary content".length());
        assertThat(response.validationStatus()).isEqualTo(ValidationStatus.PENDING);
        assertThat(savedDocument().getIssues()).isEmpty();
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "..\\..\\evil.pdf|evil.pdf",
            "a/b/c.pdf|c.pdf",
            "C:\\Users\\me\\scan.png|scan.png",
            "/etc/passwd|passwd",
            "  spaced name.pdf  |spaced name.pdf"})
    void pathSegmentsAreStrippedFromTheFileName(String original, String expected) {
        assertThat(LoanDocumentServiceImpl.sanitizeFileName(original)).isEqualTo(expected);
    }

    @Test
    void controlCharactersAreRemovedFromTheFileName() {
        assertThat(LoanDocumentServiceImpl.sanitizeFileName("sal\u0000ary\r\n.pdf")).isEqualTo("salary.pdf");
    }

    @ParameterizedTest
    @CsvSource(value = {"''", "'   '", "'.'", "'..'", "'folder/'"})
    void blankOrUnusableNamesFallBackToDocument(String original) {
        assertThat(LoanDocumentServiceImpl.sanitizeFileName(original)).isEqualTo("document");
    }

    @Test
    void aNullNameFallsBackToDocument() {
        assertThat(LoanDocumentServiceImpl.sanitizeFileName(null)).isEqualTo("document");
    }

    @Test
    void theNameIsCappedAt255Characters() {
        assertThat(LoanDocumentServiceImpl.sanitizeFileName("a".repeat(255))).hasSize(255);
        assertThat(LoanDocumentServiceImpl.sanitizeFileName("a".repeat(256))).hasSize(255);
    }

    @Test
    void aSanitizedNameIsWhatIsStored() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        DocumentResponse response = service.upload(APPLICATION_ID, DocumentType.ID_PROOF,
                file("..\\..\\evil.pdf"));

        assertThat(response.fileName()).isEqualTo("evil.pdf");
        assertThat(savedDocument().getFileName()).isEqualTo("evil.pdf");
    }

    @Test
    void aMissingContentTypeIsStoredAsNullAndALongOneIsTruncated() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        service.upload(APPLICATION_ID, DocumentType.OTHER, new MockMultipartFile("file", "a.bin", null, new byte[] {1}));
        service.upload(APPLICATION_ID, DocumentType.OTHER,
                new MockMultipartFile("file", "a.bin", "x".repeat(300), new byte[] {1}));

        ArgumentCaptor<LoanDocument> captor = ArgumentCaptor.forClass(LoanDocument.class);
        verify(documentRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getContentType()).isNull();
        assertThat(captor.getAllValues().get(1).getContentType()).hasSize(255);
    }

    @Test
    void anEmptyFileIsRejectedWithoutTouchingTheRepositories() {
        assertThatThrownBy(() -> service.upload(APPLICATION_ID, DocumentType.ID_PROOF,
                file("empty.pdf", new byte[0])))
                .isInstanceOf(InvalidLoanRequestException.class)
                .hasMessage("file is mandatory");

        verifyNoInteractions(documentRepository, applicationRepository);
    }

    @Test
    void anUnknownApplicationIsNotFoundAndNothingIsSaved() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.upload(APPLICATION_ID, DocumentType.ID_PROOF, file("a.pdf")))
                .isInstanceOf(ApplicationNotFoundException.class)
                .hasMessage("Application not found");

        verify(documentRepository, never()).save(any());
    }

    @Test
    void aSecondUploadOfTheSameTypeIsAccepted() {
        when(applicationRepository.existsById(APPLICATION_ID)).thenReturn(true);

        service.upload(APPLICATION_ID, DocumentType.ID_PROOF, file("one.pdf"));
        service.upload(APPLICATION_ID, DocumentType.ID_PROOF, file("two.pdf"));

        verify(documentRepository, org.mockito.Mockito.times(2)).save(any(LoanDocument.class));
    }
}

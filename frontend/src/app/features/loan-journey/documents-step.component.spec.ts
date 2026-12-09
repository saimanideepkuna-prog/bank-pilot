import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { ApplicationStatus, LoanApplication } from '../../core/loan/loan.models';
import { DocumentsStepComponent, MAX_UPLOAD_BYTES, fileProblem } from './documents-step.component';
import { LoanJourneyStore } from './loan-journey.store';

const application: LoanApplication = {
  applicationId: 'a1',
  profileId: 'p1',
  productId: 'PL-001',
  requestedAmount: 800000,
  tenureMonths: 36,
  status: 'DRAFT',
  loanAccountNumber: null,
  requiredDocuments: ['ID_PROOF', 'ADDRESS_PROOF', 'SALARY_SLIP'],
  createdAt: '2026-12-07T10:20:00Z',
};

const pendingStatus: ApplicationStatus = {
  applicationId: 'a1',
  status: 'DRAFT',
  priority: 'NORMAL',
  documents: [],
  pendingItems: ['Upload ID_PROOF', 'Upload ADDRESS_PROOF', 'Upload SALARY_SLIP'],
  nextStep: 'Upload the pending document so the officer can proceed.',
  updatedAt: '2026-12-07T11:00:00Z',
};

describe('fileProblem', () => {
  it('rejects empty and oversized files', () => {
    expect(fileProblem(new File([], 'empty.pdf'))).toContain('empty');
    const big = new File([new Uint8Array(MAX_UPLOAD_BYTES + 1)], 'big.pdf');
    expect(fileProblem(big)).toContain('10 MB');
  });

  it('accepts a normal file', () => {
    expect(fileProblem(new File(['pdf'], 'slip.pdf'))).toBeNull();
  });
});

describe('DocumentsStepComponent', () => {
  let fixture: ComponentFixture<DocumentsStepComponent>;
  let component: DocumentsStepComponent;
  let http: HttpTestingController;
  let store: LoanJourneyStore;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function submit(): void {
    el().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DocumentsStepComponent],
      providers: [
        LoanJourneyStore,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    store = TestBed.inject(LoanJourneyStore);
    store.application.set(application);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DocumentsStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    http.expectOne('/api/v1/loan-applications/a1/status').flush(pendingStatus);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('lists the required documents as not uploaded and preselects the first one', () => {
    expect(el().textContent).toContain('Not uploaded');
    expect(el().textContent).toContain('Upload ADDRESS_PROOF');
    expect(component.documentType.value).toBe('ID_PROOF');
  });

  it('asks for a file before uploading', () => {
    submit();

    http.expectNone('/api/v1/loan-applications/a1/documents');
    expect(el().textContent).toContain('Choose a file to upload.');
  });

  it('uploads the type and file as multipart, then refreshes the validation status', () => {
    component.documentType.setValue('SALARY_SLIP');
    component.selectedFile.set(new File(['slip'], 'salary-mismatch.pdf', { type: 'application/pdf' }));
    submit();

    const upload = http.expectOne('/api/v1/loan-applications/a1/documents');
    expect(upload.request.method).toBe('POST');
    const body = upload.request.body as FormData;
    expect(body.get('documentType')).toBe('SALARY_SLIP');
    expect((body.get('file') as File).name).toBe('salary-mismatch.pdf');
    upload.flush({
      documentId: 'd1',
      applicationId: 'a1',
      documentType: 'SALARY_SLIP',
      fileName: 'salary-mismatch.pdf',
      validationStatus: 'PENDING',
      uploadedAt: '2026-12-07T10:25:00Z',
    });

    http.expectOne('/api/v1/loan-applications/a1/status').flush({
      ...pendingStatus,
      documents: [
        {
          documentId: 'd1',
          documentType: 'SALARY_SLIP',
          validationStatus: 'NEEDS_REVIEW',
          issues: ['Income on payslip (85000) does not match bank statement credits (62000).'],
        },
      ],
      pendingItems: ['Upload ID_PROOF', 'Upload ADDRESS_PROOF'],
    });
    fixture.detectChanges();

    expect(el().textContent).toContain('Needs review');
    expect(el().textContent).toContain('does not match bank statement credits');
    expect(el().textContent).toContain('salary-mismatch.pdf');
    expect(component.documentType.value).toBe('ID_PROOF');
  });

  it('shows the API error when the upload is rejected', () => {
    component.selectedFile.set(new File(['x'], 'id.pdf'));
    submit();
    http
      .expectOne('/api/v1/loan-applications/a1/documents')
      .flush({ code: 'BAD_REQUEST', message: 'file is mandatory' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(el().textContent).toContain('file is mandatory');
    expect(store.documents()).toEqual([]);
  });
});

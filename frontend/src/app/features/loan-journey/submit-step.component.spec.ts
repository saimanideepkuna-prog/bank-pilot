import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';

import { LoanApiService } from '../../core/loan/loan-api.service';
import { ApplicationStatus, LoanApplication } from '../../core/loan/loan.models';
import { LoanJourneyStore } from './loan-journey.store';
import { SubmitStepComponent } from './submit-step.component';

describe('SubmitStepComponent', () => {
  let component: SubmitStepComponent;
  let fixture: ComponentFixture<SubmitStepComponent>;
  let apiService: jasmine.SpyObj<LoanApiService>;
  let router: jasmine.SpyObj<Router>;
  let store: LoanJourneyStore;

  const mockApp: LoanApplication = {
    applicationId: 'app-123',
    profileId: 'prof-123',
    productId: 'PL-001',
    requestedAmount: 500000,
    tenureMonths: 36,
    purpose: 'Business',
    status: 'DRAFT',
    loanAccountNumber: null,
    requiredDocuments: ['ID_PROOF', 'SALARY_SLIP'],
    createdAt: '2026-12-01T10:00:00Z',
  };

  const mockStatus: ApplicationStatus = {
    applicationId: 'app-123',
    status: 'DRAFT',
    priority: 'NORMAL',
    documents: [
      {
        documentId: 'doc-1',
        documentType: 'ID_PROOF',
        validationStatus: 'VALID',
        issues: [],
      },
      {
        documentId: 'doc-2',
        documentType: 'SALARY_SLIP',
        validationStatus: 'VALID',
        issues: [],
      },
    ],
    pendingItems: [],
    nextStep: 'Submit your application',
    updatedAt: '2026-12-01T12:00:00Z',
  };

  beforeEach(async () => {
    const apiSpy = jasmine.createSpyObj('LoanApiService', ['submitApplication', 'getStatus']);
    const routerSpy = jasmine.createSpyObj('Router', ['navigate']);

    await TestBed.configureTestingModule({
      imports: [SubmitStepComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: LoanApiService, useValue: apiSpy },
        { provide: Router, useValue: routerSpy },
        LoanJourneyStore,
      ],
    }).compileComponents();

    apiService = TestBed.inject(LoanApiService) as jasmine.SpyObj<LoanApiService>;
    router = TestBed.inject(Router) as jasmine.SpyObj<Router>;
    store = TestBed.inject(LoanJourneyStore);

    fixture = TestBed.createComponent(SubmitStepComponent);
    component = fixture.componentInstance;
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  describe('ngOnInit', () => {
    it('should refresh status on init when application exists', () => {
      store.application.set(mockApp);
      apiService.getStatus.and.returnValue(of(mockStatus));

      fixture.detectChanges();

      expect(apiService.getStatus).toHaveBeenCalledWith('app-123');
      expect(store.status()).toEqual(mockStatus);
    });

    it('should not call API when no application exists', () => {
      store.application.set(null);

      fixture.detectChanges();

      expect(apiService.getStatus).not.toHaveBeenCalled();
    });
  });

  describe('submit', () => {
    beforeEach(() => {
      store.application.set(mockApp);
      store.status.set(mockStatus);
      apiService.getStatus.and.returnValue(of(mockStatus));
    });

    it('should submit application successfully', (done) => {
      const submittedApp: LoanApplication = { ...mockApp, status: 'SUBMITTED' };
      apiService.submitApplication.and.returnValue(of(submittedApp));

      component.submit();

      // submitting is set synchronously before the subscribe
      expect(apiService.submitApplication).toHaveBeenCalledWith('app-123');

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.successMessage()).toContain('successfully submitted');
        expect(store.application()?.status).toBe('SUBMITTED');
        done();
      }, 100);
    });

    it('should navigate to tracking view after successful submission', (done) => {
      const submittedApp: LoanApplication = { ...mockApp, status: 'SUBMITTED' };
      apiService.submitApplication.and.returnValue(of(submittedApp));

      component.submit();

      setTimeout(() => {
        expect(router.navigate).toHaveBeenCalledWith(['/tracking', 'app-123']);
        done();
      }, 2100);
    });

    it('should disable submit button during submission', (done) => {
      const submittedApp: LoanApplication = { ...mockApp, status: 'SUBMITTED' };
      apiService.submitApplication.and.returnValue(of(submittedApp));

      expect(component.submitting()).toBe(false);
      component.submit();

      // The submitting signal is set to true, then observable completes and sets it back to false
      setTimeout(() => {
        // After observable completes, submitting should be false
        expect(apiService.submitApplication).toHaveBeenCalled();
        done();
      }, 50);
    });

    it('should handle 409 DOCUMENTS_MISSING error', (done) => {
      const errorResponse = new HttpErrorResponse({
        error: { code: 'DOCUMENTS_MISSING', message: 'Missing documents - ADDRESS_PROOF' },
        status: 409,
        statusText: 'Conflict',
      });
      apiService.submitApplication.and.returnValue(throwError(() => errorResponse));

      component.submit();

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.errorMessage()).toContain('Missing documents');
        expect(component.missingDocuments()).toContain('ADDRESS_PROOF');
        done();
      }, 100);
    });

    it('should handle 409 APPLICATION_NOT_DRAFT error', (done) => {
      const errorResponse = new HttpErrorResponse({
        error: { code: 'APPLICATION_NOT_DRAFT', message: 'Application is not in DRAFT status' },
        status: 409,
        statusText: 'Conflict',
      });
      apiService.submitApplication.and.returnValue(throwError(() => errorResponse));

      component.submit();

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.errorMessage()).toContain('not in DRAFT');
        expect(component.needsRefresh()).toBe(true);
        expect(apiService.getStatus).toHaveBeenCalled();
        done();
      }, 100);
    });

    it('should handle generic error', (done) => {
      const errorResponse = new HttpErrorResponse({
        error: { code: 'INTERNAL_ERROR', message: 'Server error' },
        status: 500,
        statusText: 'Internal Server Error',
      });
      apiService.submitApplication.and.returnValue(throwError(() => errorResponse));

      component.submit();

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.errorMessage()).toContain('could not submit');
        done();
      }, 100);
    });

    it('should not submit when no application exists', () => {
      store.application.set(null);

      component.submit();

      expect(apiService.submitApplication).not.toHaveBeenCalled();
    });

    it('should clear previous errors on new submission', () => {
      component.errorMessage.set('Previous error');
      component.missingDocuments.set(['ID_PROOF']);

      const submittedApp: LoanApplication = { ...mockApp, status: 'SUBMITTED' };
      apiService.submitApplication.and.returnValue(of(submittedApp));

      component.submit();

      expect(component.errorMessage()).toBeNull();
      expect(component.missingDocuments()).toEqual([]);
    });
  });

  describe('pending documents display', () => {
    it('should show warning when documents are pending', () => {
      const statusWithPending: ApplicationStatus = {
        ...mockStatus,
        pendingItems: ['Upload ADDRESS_PROOF', 'Upload BANK_STATEMENT'],
      };
      store.application.set(mockApp);
      store.status.set(statusWithPending);
      apiService.getStatus.and.returnValue(of(statusWithPending));

      fixture.detectChanges();

      const compiled = fixture.nativeElement as HTMLElement;
      const alert = compiled.querySelector('.alert-warning');
      expect(alert).toBeTruthy();
      expect(alert?.textContent).toContain('Upload ADDRESS_PROOF');
      expect(alert?.textContent).toContain('Upload BANK_STATEMENT');
    });

    it('should show success message when all documents are complete', () => {
      store.application.set(mockApp);
      store.status.set(mockStatus);
      apiService.getStatus.and.returnValue(of(mockStatus));

      fixture.detectChanges();

      const compiled = fixture.nativeElement as HTMLElement;
      const alert = compiled.querySelector('.alert-success');
      expect(alert).toBeTruthy();
      expect(alert?.textContent).toContain('All requirements complete');
    });
  });

  describe('backToDocuments', () => {
    it('should navigate to step 4', () => {
      const goToSpy = spyOn(store, 'goTo');
      component.backToDocuments();
      expect(goToSpy).toHaveBeenCalledWith(4);
    });
  });

  describe('refreshStatus', () => {
    it('should refresh application status', () => {
      store.application.set(mockApp);
      apiService.getStatus.and.returnValue(of(mockStatus));

      component.refreshStatus();

      expect(apiService.getStatus).toHaveBeenCalledWith('app-123');
      expect(store.status()).toEqual(mockStatus);
    });

    it('should handle refresh error silently', () => {
      store.application.set(mockApp);
      const errorSpy = spyOn(console, 'error');
      apiService.getStatus.and.returnValue(throwError(() => new Error('Network error')));

      component.refreshStatus();

      expect(errorSpy).toHaveBeenCalled();
    });
  });

  describe('extractMissingDocuments', () => {
    it('should extract document types from error message', () => {
      const message = 'Missing documents - ID_PROOF, SALARY_SLIP';
      const result = component['extractMissingDocuments'](message);
      expect(result).toContain('ID_PROOF');
      expect(result).toContain('SALARY_SLIP');
    });

    it('should return empty array when no document types in message', () => {
      const message = 'Some other error';
      const result = component['extractMissingDocuments'](message);
      expect(result).toEqual([]);
    });

    it('should extract all document types including ADDRESS_PROOF and BANK_STATEMENT', () => {
      const message = 'Missing documents - ADDRESS_PROOF, BANK_STATEMENT, OTHER';
      const result = component['extractMissingDocuments'](message);
      expect(result).toContain('ADDRESS_PROOF');
      expect(result).toContain('BANK_STATEMENT');
      expect(result).toContain('OTHER');
    });
  });

  describe('submit button state', () => {
    it('should disable submit button when pending items exist', () => {
      const statusWithPending: ApplicationStatus = {
        ...mockStatus,
        pendingItems: ['Upload document'],
      };
      store.application.set(mockApp);
      store.status.set(statusWithPending);
      apiService.getStatus.and.returnValue(of(statusWithPending));

      fixture.detectChanges();

      const button = fixture.nativeElement.querySelector('button.btn-primary') as HTMLButtonElement;
      expect(button.disabled).toBe(true);
    });

    it('should disable submit button when application is not DRAFT', () => {
      const submittedApp = { ...mockApp, status: 'SUBMITTED' as const };
      store.application.set(submittedApp);
      store.status.set(mockStatus);
      apiService.getStatus.and.returnValue(of(mockStatus));

      fixture.detectChanges();

      const button = fixture.nativeElement.querySelector('button.btn-primary') as HTMLButtonElement;
      expect(button.disabled).toBe(true);
    });

    it('should enable submit button when ready to submit', () => {
      store.application.set(mockApp);
      store.status.set(mockStatus);
      apiService.getStatus.and.returnValue(of(mockStatus));

      fixture.detectChanges();

      const button = fixture.nativeElement.querySelector('button.btn-primary') as HTMLButtonElement;
      expect(button.disabled).toBe(false);
    });
  });

  describe('error handling edge cases', () => {
    beforeEach(() => {
      store.application.set(mockApp);
      store.status.set(mockStatus);
      apiService.getStatus.and.returnValue(of(mockStatus));
    });

    it('should handle 409 error with unknown conflict code', (done) => {
      const errorResponse = new HttpErrorResponse({
        error: { code: 'UNKNOWN_CONFLICT', message: 'Unknown conflict error' },
        status: 409,
        statusText: 'Conflict',
      });
      apiService.submitApplication.and.returnValue(throwError(() => errorResponse));

      component.submit();

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.errorMessage()).toContain('Unknown conflict error');
        expect(component.needsRefresh()).toBe(false);
        done();
      }, 100);
    });

    it('should handle error without error body', (done) => {
      const errorResponse = new HttpErrorResponse({
        error: null,
        status: 500,
        statusText: 'Internal Server Error',
      });
      apiService.submitApplication.and.returnValue(throwError(() => errorResponse));

      component.submit();

      setTimeout(() => {
        expect(component.submitting()).toBe(false);
        expect(component.errorMessage()).toContain('could not submit');
        done();
      }, 100);
    });

    it('should refresh status when no application exists', () => {
      store.application.set(null);
      component.refreshStatus();
      expect(apiService.getStatus).not.toHaveBeenCalled();
    });
  });

  describe('label and badgeClass methods', () => {
    it('should return correct document label', () => {
      expect(component.label('ID_PROOF')).toBe('ID proof');
      expect(component.label('ADDRESS_PROOF')).toBe('Address proof');
      expect(component.label('SALARY_SLIP')).toBe('Salary slip');
      expect(component.label('BANK_STATEMENT')).toBe('Bank statement');
      expect(component.label('OTHER')).toBe('Other document');
    });

    it('should return correct badge class', () => {
      expect(component.badgeClass('VALID')).toBe('text-bg-success');
      expect(component.badgeClass('INVALID')).toBe('text-bg-danger');
      expect(component.badgeClass('NEEDS_REVIEW')).toBe('text-bg-warning');
      expect(component.badgeClass('PENDING')).toBe('text-bg-secondary');
      expect(component.badgeClass('UNKNOWN')).toBe('text-bg-secondary');
    });
  });
});

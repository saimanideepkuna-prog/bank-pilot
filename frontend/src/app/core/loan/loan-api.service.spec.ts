import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';

import { API_BASE_URL } from '../auth/api-base-url';
import { LoanApiService } from './loan-api.service';
import {
  AnalyzeNeedRequest,
  ApplicationStatus,
  CreateLoanApplicationRequest,
  LoanApplication,
  LoanDocument,
  NeedAnalysis,
  Notification,
  Profile,
} from './loan.models';

describe('LoanApiService', () => {
  let service: LoanApiService;
  let httpMock: HttpTestingController;
  const baseUrl = 'http://test-api';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        LoanApiService,
        { provide: API_BASE_URL, useValue: baseUrl },
      ],
    });
    service = TestBed.inject(LoanApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('getProfile', () => {
    it('should fetch profile by ID', () => {
      const mockProfile: Profile = {
        profileId: 'prof-123',
        profileType: 'INDIVIDUAL',
        name: 'John Doe',
        email: 'john@example.com',
        phone: '1234567890',
        tier: 'STANDARD',
        createdAt: '2026-12-01T10:00:00Z',
      };

      service.getProfile('prof-123').subscribe((profile) => {
        expect(profile).toEqual(mockProfile);
      });

      const req = httpMock.expectOne(`${baseUrl}/profiles/prof-123`);
      expect(req.request.method).toBe('GET');
      req.flush(mockProfile);
    });
  });

  describe('analyzeNeed', () => {
    it('should post need analysis request', () => {
      const request: AnalyzeNeedRequest = {
        profileId: 'prof-123',
        description: 'Need a home loan',
        monthlyIncome: 50000,
        requestedAmount: 1000000,
      };

      const mockAnalysis: NeedAnalysis = {
        suggestedCategory: 'HOME',
        suggestedProduct: {
          productId: 'HL-001',
          name: 'Home Loan',
          category: 'HOME',
        },
        requiredDocuments: ['ID_PROOF', 'ADDRESS_PROOF'],
        eligibility: 'LIKELY_ELIGIBLE',
        reasons: ['Income meets requirement'],
      };

      service.analyzeNeed(request).subscribe((analysis) => {
        expect(analysis).toEqual(mockAnalysis);
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-needs/analyze`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(mockAnalysis);
    });
  });

  describe('createApplication', () => {
    it('should create loan application', () => {
      const request: CreateLoanApplicationRequest = {
        profileId: 'prof-123',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        purpose: 'Business expansion',
      };

      const mockApp: LoanApplication = {
        applicationId: 'app-123',
        profileId: 'prof-123',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        purpose: 'Business expansion',
        status: 'DRAFT',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF', 'SALARY_SLIP'],
        createdAt: '2026-12-01T10:00:00Z',
      };

      service.createApplication(request).subscribe((app) => {
        expect(app).toEqual(mockApp);
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(mockApp);
    });
  });

  describe('uploadDocument', () => {
    it('should upload document with multipart form data', () => {
      const file = new File(['test content'], 'test.pdf', { type: 'application/pdf' });
      const mockDoc: LoanDocument = {
        documentId: 'doc-123',
        applicationId: 'app-123',
        documentType: 'ID_PROOF',
        fileName: 'test.pdf',
        validationStatus: 'PENDING',
        uploadedAt: '2026-12-01T10:00:00Z',
      };

      service.uploadDocument('app-123', 'ID_PROOF', file).subscribe((doc) => {
        expect(doc).toEqual(mockDoc);
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-123/documents`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body instanceof FormData).toBe(true);
      req.flush(mockDoc);
    });
  });

  describe('getStatus', () => {
    it('should fetch application status', () => {
      const mockStatus: ApplicationStatus = {
        applicationId: 'app-123',
        status: 'DRAFT',
        priority: 'NORMAL',
        documents: [],
        pendingItems: ['Upload ID proof'],
        nextStep: 'Upload required documents',
        updatedAt: '2026-12-01T10:00:00Z',
      };

      service.getStatus('app-123').subscribe((status) => {
        expect(status).toEqual(mockStatus);
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-123/status`);
      expect(req.request.method).toBe('GET');
      req.flush(mockStatus);
    });
  });

  describe('getNotifications', () => {
    it('should fetch all notifications', () => {
      const mockNotifications: Notification[] = [
        {
          notificationId: 'notif-1',
          profileId: 'prof-123',
          type: 'STATUS_UPDATE',
          title: 'Application Update',
          message: 'Your application is under review',
          applicationId: 'app-123',
          read: false,
          createdAt: '2026-12-01T10:00:00Z',
        },
      ];

      service.getNotifications('prof-123').subscribe((notifications) => {
        expect(notifications).toEqual(mockNotifications);
      });

      const req = httpMock.expectOne(`${baseUrl}/profiles/prof-123/notifications`);
      expect(req.request.method).toBe('GET');
      req.flush(mockNotifications);
    });

    it('should fetch unread notifications only', () => {
      service.getNotifications('prof-123', true).subscribe();

      const req = httpMock.expectOne(`${baseUrl}/profiles/prof-123/notifications?unreadOnly=true`);
      expect(req.request.method).toBe('GET');
      req.flush([]);
    });
  });

  describe('markNotificationRead', () => {
    it('should mark notification as read', () => {
      const mockNotification: Notification = {
        notificationId: 'notif-1',
        profileId: 'prof-123',
        type: 'STATUS_UPDATE',
        title: 'Application Update',
        message: 'Your application is under review',
        applicationId: 'app-123',
        read: true,
        createdAt: '2026-12-01T10:00:00Z',
      };

      service.markNotificationRead('notif-1').subscribe((notification) => {
        expect(notification.read).toBe(true);
      });

      const req = httpMock.expectOne(`${baseUrl}/notifications/notif-1/read`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({});
      req.flush(mockNotification);
    });
  });

  describe('submitApplication', () => {
    it('should submit application successfully', () => {
      const mockApp: LoanApplication = {
        applicationId: 'app-123',
        profileId: 'prof-123',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        purpose: 'Business expansion',
        status: 'SUBMITTED',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF', 'SALARY_SLIP'],
        createdAt: '2026-12-01T10:00:00Z',
      };

      service.submitApplication('app-123').subscribe((app) => {
        expect(app.status).toBe('SUBMITTED');
        expect(app.applicationId).toBe('app-123');
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-123/submit`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({});
      req.flush(mockApp);
    });

    it('should handle 409 DOCUMENTS_MISSING error', () => {
      service.submitApplication('app-123').subscribe({
        next: () => fail('should have failed'),
        error: (error: HttpErrorResponse) => {
          expect(error.status).toBe(409);
          expect(error.error.code).toBe('DOCUMENTS_MISSING');
          expect(error.error.message).toContain('Missing documents');
        },
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-123/submit`);
      req.flush(
        { code: 'DOCUMENTS_MISSING', message: 'Missing documents - ID_PROOF' },
        { status: 409, statusText: 'Conflict' }
      );
    });

    it('should handle 409 APPLICATION_NOT_DRAFT error', () => {
      service.submitApplication('app-123').subscribe({
        next: () => fail('should have failed'),
        error: (error: HttpErrorResponse) => {
          expect(error.status).toBe(409);
          expect(error.error.code).toBe('APPLICATION_NOT_DRAFT');
        },
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-123/submit`);
      req.flush(
        { code: 'APPLICATION_NOT_DRAFT', message: 'Application is not in DRAFT status' },
        { status: 409, statusText: 'Conflict' }
      );
    });

    it('should handle 404 NOT_FOUND error', () => {
      service.submitApplication('app-999').subscribe({
        next: () => fail('should have failed'),
        error: (error: HttpErrorResponse) => {
          expect(error.status).toBe(404);
        },
      });

      const req = httpMock.expectOne(`${baseUrl}/loan-applications/app-999/submit`);
      req.flush(
        { code: 'NOT_FOUND', message: 'Application not found' },
        { status: 404, statusText: 'Not Found' }
      );
    });
  });
});

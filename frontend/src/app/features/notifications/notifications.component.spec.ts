import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { ApplicationStatus } from '../../core/loan/loan.models';
import { AppNotification, NOTIFICATION_POLL_INTERVAL_MS } from '../../core/notification/notification.models';
import { NotificationsComponent } from './notifications.component';

const APP_ID = '7c9e6679-7425-40de-944b-e07fc1f90ae7';

const notification = (overrides: Partial<AppNotification> = {}): AppNotification => ({
  notificationId: 'n1',
  profileId: 'p1',
  type: 'DOCUMENT_REQUEST',
  title: 'Document required',
  message: 'Please upload your address proof.',
  applicationId: APP_ID,
  read: false,
  createdAt: '2026-12-07T11:05:00Z',
  ...overrides,
});

const status: ApplicationStatus = {
  applicationId: APP_ID,
  status: 'UNDER_REVIEW',
  priority: 'NORMAL',
  documents: [
    {
      documentId: 'd1',
      documentType: 'SALARY_SLIP',
      validationStatus: 'NEEDS_REVIEW',
      issues: ['Income on payslip (85000) does not match bank statement credits (62000).'],
    },
  ],
  pendingItems: ['Upload ADDRESS_PROOF'],
  nextStep: 'Upload the pending document so the officer can proceed.',
  updatedAt: '2026-12-07T11:00:00Z',
};

describe('NotificationsComponent', () => {
  let fixture: ComponentFixture<NotificationsComponent>;
  let httpMock: HttpTestingController;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const component = (): NotificationsComponent => fixture.componentInstance;

  function setSession(profileId: string | null): void {
    sessionStorage.setItem(
      'bankpilot.session',
      JSON.stringify({
        userId: 'u1',
        userType: profileId ? 'CUSTOMER' : 'BANK_EMPLOYEE',
        username: 'priya.sharma',
        apiKey: 'bp_key',
        profileId,
      })
    );
  }

  function createPage(): void {
    fixture = TestBed.createComponent(NotificationsComponent);
    fixture.detectChanges();
  }

  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [NotificationsComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
        // Keep the periodic refresh out of these tests; the initial load and on-demand refreshes still run.
        { provide: NOTIFICATION_POLL_INTERVAL_MS, useValue: 1_000_000_000 },
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    sessionStorage.clear();
  });

  describe('for a customer', () => {
    beforeEach(() => {
      setSession('p1');
      createPage();
      httpMock.expectOne('/api/v1/profiles/p1/notifications').flush([notification()]);
      fixture.detectChanges();
    });

    it('renders the notifications with their type and title', () => {
      expect(el().textContent).toContain('Document required');
      expect(el().textContent).toContain('Document request');
      expect(el().textContent).toContain('Please upload your address proof.');
    });

    it('shows the unread count and a new badge for unread items', () => {
      expect(el().textContent).toContain('1 unread');
      expect(el().querySelector('.badge.bg-primary')?.textContent).toContain('New');
    });

    it('reloads with unreadOnly when the unread filter is switched on', () => {
      component().setUnreadOnly(true);
      httpMock.expectOne('/api/v1/profiles/p1/notifications?unreadOnly=true').flush([]);
      fixture.detectChanges();
      expect(el().textContent).toContain('No notifications to show.');
    });

    it('reloads with the type filter when a type is chosen', () => {
      component().setTypeFilter('URGENT_ALERT');
      httpMock.expectOne('/api/v1/profiles/p1/notifications?type=URGENT_ALERT').flush([]);
    });

    it('marks a notification as read and updates the list', () => {
      component().markRead('n1');
      httpMock.expectOne('/api/v1/notifications/n1/read').flush(notification({ read: true }));
      fixture.detectChanges();

      expect(component().unreadCount()).toBe(0);
      expect(el().textContent).not.toContain('1 unread');
    });

    it('shows an error when marking as read fails', () => {
      component().markRead('n1');
      httpMock.expectOne('/api/v1/notifications/n1/read').flush(
        { code: 'NOT_FOUND', message: 'Notification not found' },
        { status: 404, statusText: 'Not Found' }
      );
      fixture.detectChanges();

      expect(el().textContent).toContain('Notification not found');
    });

    it('tracks the application linked to a notification and shows documents and pending items', () => {
      component().trackApplication(APP_ID);
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(status);
      fixture.detectChanges();

      expect(el().textContent).toContain('Under review');
      expect(el().textContent).toContain('Upload ADDRESS_PROOF');
      expect(el().textContent).toContain('Salary slip');
      expect(el().textContent).toContain('Needs review');
      expect(el().textContent).toContain('does not match bank statement credits');
    });

    it('checks the status of an application ID entered in the form', () => {
      component().trackForm.setValue({ applicationId: APP_ID });
      component().onTrackSubmit();
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(status);
    });

    it('does not call the API for an invalid application ID', () => {
      component().trackForm.setValue({ applicationId: 'not-a-uuid' });
      component().onTrackSubmit();
      fixture.detectChanges();

      expect(el().textContent).toContain('Enter a valid application ID.');
    });

    it('shows an error when the status cannot be loaded', () => {
      component().trackApplication(APP_ID);
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(
        { code: 'NOT_FOUND', message: 'Application not found' },
        { status: 404, statusText: 'Not Found' }
      );
      fixture.detectChanges();

      expect(el().textContent).toContain('Application not found');
    });

    it('asks the customer to track an application before flagging urgency', () => {
      component().onPrioritySubmit();
      fixture.detectChanges();

      expect(el().textContent).toContain('Track an application first.');
      expect(el().textContent).toContain('Track an application above to flag it as urgent.');
    });

    it('flags the tracked application as urgent and shows alternative options', () => {
      component().trackApplication(APP_ID);
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(status);

      component().priorityForm.setValue({
        priority: 'URGENT',
        reason: 'Medical emergency',
        deadline: '2099-12-15',
      });
      component().onPrioritySubmit();

      const req = httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/priority`);
      expect(req.request.body).toEqual({ priority: 'URGENT', reason: 'Medical emergency', deadline: '2099-12-15' });
      req.flush({
        applicationId: APP_ID,
        priority: 'URGENT',
        deadline: '2099-12-15',
        alternativeSuggestions: ['Overdraft facility up to 50000'],
      });
      // The status is refreshed after a successful priority change.
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush({ ...status, priority: 'URGENT' });
      httpMock.expectOne('/api/v1/profiles/p1/notifications').flush([notification()]);
      fixture.detectChanges();

      expect(el().textContent).toContain('Priority set to urgent.');
      expect(el().textContent).toContain('Overdraft facility up to 50000');
    });

    it('does not send a priority change with a deadline in the past', () => {
      component().trackApplication(APP_ID);
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(status);

      component().priorityForm.setValue({ priority: 'URGENT', reason: '', deadline: '2000-01-01' });
      component().onPrioritySubmit();
      fixture.detectChanges();

      expect(component().priorityForm.controls.deadline.errors?.['pastDate']).toBeTruthy();
      expect(el().textContent).toContain('The deadline must be today or a later date.');
    });

    it('shows an error when the priority change is rejected', () => {
      component().trackApplication(APP_ID);
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/status`).flush(status);

      component().priorityForm.setValue({ priority: 'URGENT', reason: '', deadline: '' });
      component().onPrioritySubmit();
      httpMock.expectOne(`/api/v1/loan-applications/${APP_ID}/priority`).flush(
        { code: 'BAD_REQUEST', message: 'deadline must be a future date' },
        { status: 400, statusText: 'Bad Request' }
      );
      fixture.detectChanges();

      expect(el().textContent).toContain('deadline must be a future date');
    });
  });

  describe('when the list cannot be loaded', () => {
    it('shows a friendly error message', () => {
      setSession('p1');
      createPage();
      httpMock.expectOne('/api/v1/profiles/p1/notifications').flush(
        {},
        { status: 500, statusText: 'Server Error' }
      );
      fixture.detectChanges();

      expect(el().textContent).toContain('We could not load your notifications. Please try again.');
    });
  });

  describe('for a bank employee', () => {
    it('shows the customer-only message and makes no API calls', () => {
      setSession(null);
      createPage();
      fixture.detectChanges();

      expect(el().textContent).toContain('Notifications are available to customer accounts.');
      httpMock.expectNone(() => true);
    });
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../auth/api-base-url';
import { AppNotification, PriorityResult } from './notification.models';
import { NotificationApiService } from './notification-api.service';

describe('NotificationApiService', () => {
  let service: NotificationApiService;
  let httpMock: HttpTestingController;

  const notification: AppNotification = {
    notificationId: 'n1',
    profileId: 'p1',
    type: 'DOCUMENT_REQUEST',
    title: 'Document required',
    message: 'Please upload your address proof.',
    applicationId: 'a1',
    read: false,
    createdAt: '2026-12-07T11:05:00Z',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    service = TestBed.inject(NotificationApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('lists notifications for a profile without filter parameters by default', () => {
    service.listNotifications('p1').subscribe((items) => expect(items).toEqual([notification]));

    const req = httpMock.expectOne('/api/v1/profiles/p1/notifications');
    expect(req.request.method).toBe('GET');
    req.flush([notification]);
  });

  it('sends unreadOnly and type filters as query parameters', () => {
    service.listNotifications('p1', { unreadOnly: true, type: 'EMI_REMINDER' }).subscribe();

    const req = httpMock.expectOne('/api/v1/profiles/p1/notifications?unreadOnly=true&type=EMI_REMINDER');
    req.flush([]);
  });

  it('marks a notification as read with PUT', () => {
    service.markRead('n1').subscribe((updated) => expect(updated.read).toBeTrue());

    const req = httpMock.expectOne('/api/v1/notifications/n1/read');
    expect(req.request.method).toBe('PUT');
    req.flush({ ...notification, read: true });
  });

  it('sets the priority of an application with the request body', () => {
    const result: PriorityResult = {
      applicationId: 'a1',
      priority: 'URGENT',
      deadline: '2026-12-15',
      alternativeSuggestions: ['Overdraft facility up to 50000'],
    };
    service
      .setPriority('a1', { priority: 'URGENT', reason: 'Medical emergency', deadline: '2026-12-15' })
      .subscribe((response) => expect(response).toEqual(result));

    const req = httpMock.expectOne('/api/v1/loan-applications/a1/priority');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ priority: 'URGENT', reason: 'Medical emergency', deadline: '2026-12-15' });
    req.flush(result);
  });
});

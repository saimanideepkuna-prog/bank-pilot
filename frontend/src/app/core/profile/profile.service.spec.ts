import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../auth/api-base-url';
import { ProfileService } from './profile.service';

describe('ProfileService', () => {
  let service: ProfileService;
  let testing: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: API_BASE_URL, useValue: '/api/v1' }],
    });
    service = TestBed.inject(ProfileService);
    testing = TestBed.inject(HttpTestingController);
  });

  afterEach(() => testing.verify());

  it('loads the profile by id', () => {
    service.getProfile('p1').subscribe();
    const req = testing.expectOne('/api/v1/profiles/p1');
    expect(req.request.method).toBe('GET');
    req.flush({ profileId: 'p1' });
  });

  it('loads linked accounts and loans', () => {
    service.listLinkedProducts('p1').subscribe();
    const req = testing.expectOne('/api/v1/profiles/p1/linked-products');
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('loads notifications for the profile', () => {
    service.listNotifications('p1').subscribe();
    const req = testing.expectOne('/api/v1/profiles/p1/notifications');
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('marks a notification as read', () => {
    service.markNotificationRead('n1').subscribe();
    const req = testing.expectOne('/api/v1/notifications/n1/read');
    expect(req.request.method).toBe('PUT');
    req.flush({ notificationId: 'n1', read: true });
  });
});

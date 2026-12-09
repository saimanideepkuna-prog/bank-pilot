import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../auth/api-base-url';
import { AuthSession } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';
import { apiKeyInterceptor } from './api-key.interceptor';

describe('apiKeyInterceptor', () => {
  let http: HttpClient;
  let testing: HttpTestingController;
  let auth: AuthService;

  const session: AuthSession = {
    userId: 'u1',
    userType: 'CUSTOMER',
    username: 'priya.sharma',
    apiKey: 'bp_live_key',
    profileId: 'p1',
  };

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([apiKeyInterceptor])),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    http = TestBed.inject(HttpClient);
    testing = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => {
    testing.verify();
    sessionStorage.clear();
  });

  it('adds the x-api-key header to BankPilot API calls after sign-in', () => {
    auth.startSession(session);
    http.get('/api/v1/profiles/p1').subscribe();

    const req = testing.expectOne('/api/v1/profiles/p1');
    expect(req.request.headers.get('x-api-key')).toBe('bp_live_key');
    req.flush({});
  });

  it('does not add the header before sign-in', () => {
    http.get('/api/v1/auth/login').subscribe();

    const req = testing.expectOne('/api/v1/auth/login');
    expect(req.request.headers.has('x-api-key')).toBeFalse();
    req.flush({});
  });

  it('does not send the key to other hosts', () => {
    auth.startSession(session);
    http.get('https://example.com/data').subscribe();

    const req = testing.expectOne('https://example.com/data');
    expect(req.request.headers.has('x-api-key')).toBeFalse();
    req.flush({});
  });
});

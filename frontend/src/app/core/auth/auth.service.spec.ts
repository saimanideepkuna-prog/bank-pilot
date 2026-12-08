import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from './api-base-url';
import { AuthSession } from './auth.models';
import { AuthService, SESSION_STORAGE_KEY } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  const session: AuthSession = {
    userId: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
    userType: 'CUSTOMER',
    username: 'priya.sharma',
    apiKey: 'bp_test_key',
    profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
  };

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('posts credentials to /auth/login and returns the session without storing it yet', () => {
    let received: AuthSession | undefined;
    service.login({ username: 'priya.sharma', password: 'Pass@1234' }).subscribe((s) => (received = s));

    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ username: 'priya.sharma', password: 'Pass@1234' });
    req.flush(session);

    expect(received).toEqual(session);
    // Not signed in until the MFA step succeeds.
    expect(service.isAuthenticated()).toBeFalse();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('stores the session only when startSession is called', () => {
    service.startSession(session);

    expect(service.isAuthenticated()).toBeTrue();
    expect(service.session()).toEqual(session);
    expect(JSON.parse(sessionStorage.getItem(SESSION_STORAGE_KEY) ?? 'null')).toEqual(session);
  });

  it('does not store anything when login fails', () => {
    let error: HttpErrorResponse | undefined;
    service.login({ username: 'priya.sharma', password: 'wrong' }).subscribe({ error: (e) => (error = e) });

    http.expectOne('/api/v1/auth/login').flush(
      { code: 'INVALID_CREDENTIALS', message: 'Invalid username or password' },
      { status: 401, statusText: 'Unauthorized' },
    );

    expect(error?.status).toBe(401);
    expect(service.isAuthenticated()).toBeFalse();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('clears the stored session on logout', () => {
    service.startSession(session);

    service.logout();

    expect(service.isAuthenticated()).toBeFalse();
    expect(sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });
});

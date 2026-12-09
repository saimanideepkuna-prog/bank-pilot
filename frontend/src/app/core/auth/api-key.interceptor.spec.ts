import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from './api-base-url';
import { apiKeyInterceptor } from './api-key.interceptor';
import { AuthService, SESSION_STORAGE_KEY } from './auth.service';

describe('apiKeyInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  function setup(storedSession: object | null): void {
    sessionStorage.clear();
    if (storedSession) {
      sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(storedSession));
    }
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([apiKeyInterceptor])),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  }

  afterEach(() => {
    controller.verify();
    sessionStorage.clear();
  });

  it('sends the stored API key on API calls', () => {
    setup({ apiKey: 'bp_key', username: 'priya', userType: 'CUSTOMER', userId: 'u1', profileId: 'p1' });
    http.get('/api/v1/loan-products').subscribe();
    const req = controller.expectOne('/api/v1/loan-products');
    expect(req.request.headers.get('x-api-key')).toBe('bp_key');
    req.flush([]);
  });

  it('does not send the key on login or signup', () => {
    setup({ apiKey: 'bp_key', username: 'priya', userType: 'CUSTOMER', userId: 'u1', profileId: 'p1' });
    http.post('/api/v1/auth/login', {}).subscribe();
    http.post('/api/v1/auth/signup', {}).subscribe();
    expect(controller.expectOne('/api/v1/auth/login').request.headers.has('x-api-key')).toBeFalse();
    expect(controller.expectOne('/api/v1/auth/signup').request.headers.has('x-api-key')).toBeFalse();
  });

  it('ignores requests to other hosts', () => {
    setup({ apiKey: 'bp_key', username: 'priya', userType: 'CUSTOMER', userId: 'u1', profileId: 'p1' });
    http.get('https://example.com/data').subscribe();
    expect(controller.expectOne('https://example.com/data').request.headers.has('x-api-key')).toBeFalse();
  });

  it('ends the session and returns to login on a 401', () => {
    setup({ apiKey: 'stale', username: 'priya', userType: 'CUSTOMER', userId: 'u1', profileId: 'p1' });
    const router = TestBed.inject(Router);
    const navigate = spyOn(router, 'navigateByUrl').and.resolveTo(true);

    http.get('/api/v1/profiles/p1').subscribe({ error: () => undefined });
    controller
      .expectOne('/api/v1/profiles/p1')
      .flush({ code: 'UNAUTHORIZED', message: 'Missing or invalid API key' }, { status: 401, statusText: 'Unauthorized' });

    expect(TestBed.inject(AuthService).isAuthenticated()).toBeFalse();
    expect(navigate).toHaveBeenCalledWith('/login');
  });
});

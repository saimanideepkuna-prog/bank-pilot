import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { By } from '@angular/platform-browser';

import { MfaService } from '../../core/auth/mfa.service';
import { MfaVerificationComponent } from '../mfa/mfa-verification.component';
import { LoginComponent, loginErrorMessage } from './login.component';

describe('LoginComponent', () => {
  let fixture: ComponentFixture<LoginComponent>;
  let component: LoginComponent;
  let http: HttpTestingController;
  let router: Router;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function fill(username: string, password: string): void {
    component.form.setValue({ username, password });
    fixture.detectChanges();
  }

  function submit(): void {
    el().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('renders the username and password fields and a sign-in button', () => {
    expect(el().querySelector('input#username')).toBeTruthy();
    expect(el().querySelector('input#password')?.getAttribute('type')).toBe('password');
    expect(el().querySelector('button[type="submit"]')?.textContent).toContain('Sign in');
  });

  it('shows required-field errors and sends no request when submitted empty', () => {
    submit();

    expect(el().textContent).toContain('Username is required.');
    expect(el().textContent).toContain('Password is required.');
    http.expectNone('/api/v1/auth/login');
  });

  it('rejects a password longer than 72 bytes without calling the API', () => {
    fill('priya.sharma', 'a'.repeat(73));
    submit();

    expect(el().textContent).toContain('Password must be at most 72 bytes.');
    http.expectNone('/api/v1/auth/login');
  });

  /** Enters valid credentials and completes the API call, leaving the page on the MFA step. */
  function passPasswordStep(): void {
    fill('priya.sharma', 'Pass@1234');
    submit();
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ username: 'priya.sharma', password: 'Pass@1234' });
    req.flush({ userId: 'u1', userType: 'CUSTOMER', username: 'priya.sharma', apiKey: 'bp_key', profileId: 'p1' });
    fixture.detectChanges();
  }

  function mfaStep(): MfaVerificationComponent {
    return fixture.debugElement.query(By.directive(MfaVerificationComponent)).componentInstance as MfaVerificationComponent;
  }

  it('moves to the code step after the password is accepted, without storing the session yet', () => {
    passPasswordStep();

    expect(component.step()).toBe('mfa');
    expect(el().querySelector('#mfa-code')).toBeTruthy();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    expect(sessionStorage.getItem('bankpilot.session')).toBeNull();
  });

  it('signs in, stores the session and navigates to home after the right code', () => {
    passPasswordStep();

    const code = TestBed.inject(MfaService).demoCode() ?? '';
    mfaStep().form.setValue({ code });
    mfaStep().verify();

    expect(router.navigateByUrl).toHaveBeenCalledWith('/home');
    expect(sessionStorage.getItem('bankpilot.session')).toContain('bp_key');
  });

  it('rejects a wrong code and stays on the code step', () => {
    passPasswordStep();

    const right = TestBed.inject(MfaService).demoCode();
    mfaStep().form.setValue({ code: right === '111111' ? '222222' : '111111' });
    mfaStep().verify();
    fixture.detectChanges();

    expect(el().textContent).toContain('Incorrect code');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    expect(component.step()).toBe('mfa');
  });

  it('shows the invalid-credentials message on 401 and re-enables the button', () => {
    fill('priya.sharma', 'wrong-pass');
    submit();

    http.expectOne('/api/v1/auth/login').flush(
      { code: 'INVALID_CREDENTIALS', message: 'Invalid username or password' },
      { status: 401, statusText: 'Unauthorized' },
    );
    fixture.detectChanges();

    const alert = el().querySelector('[role="alert"]');
    expect(alert?.textContent).toContain('Invalid username or password.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    expect(component.submitting()).toBeFalse();
    expect((el().querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBeFalse();
  });

  it('disables the button while the request is in flight', () => {
    fill('priya.sharma', 'Pass@1234');
    submit();

    expect((el().querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBeTrue();
    http.expectOne('/api/v1/auth/login').flush({});
  });
});

describe('loginErrorMessage', () => {
  const httpError = (status: number, body: unknown = null): HttpErrorResponse =>
    new HttpErrorResponse({ status, error: body });

  it('maps 401 to invalid credentials', () => {
    expect(loginErrorMessage(httpError(401))).toBe('Invalid username or password.');
  });

  it('shows the API message for 400 responses', () => {
    expect(loginErrorMessage(httpError(400, { code: 'BAD_REQUEST', message: 'password is mandatory' })))
      .toBe('password is mandatory');
  });

  it('explains when the server cannot be reached', () => {
    expect(loginErrorMessage(httpError(0))).toContain('could not reach');
  });

  it('falls back to a generic message for anything else', () => {
    expect(loginErrorMessage(httpError(500))).toContain('Something went wrong');
    expect(loginErrorMessage(new Error('boom'))).toContain('Something went wrong');
  });
});

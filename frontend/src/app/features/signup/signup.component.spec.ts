import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { By } from '@angular/platform-browser';

import { MfaService } from '../../core/auth/mfa.service';
import { MfaVerificationComponent } from '../mfa/mfa-verification.component';
import { SignupComponent, signUpErrorMessage } from './signup.component';

describe('SignupComponent', () => {
  let fixture: ComponentFixture<SignupComponent>;
  let component: SignupComponent;
  let http: HttpTestingController;
  let router: Router;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  const customer = {
    userType: 'CUSTOMER' as const,
    name: 'Priya Sharma',
    email: 'priya.sharma@example.com',
    phone: '+919876543210',
    username: 'priya.sharma',
    password: 'Pass@1234',
  };

  function fillCustomer(): void {
    component.form.patchValue({ ...customer, confirmPassword: customer.password });
    fixture.detectChanges();
  }

  function submit(): void {
    el().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [SignupComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(SignupComponent);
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

  it('renders all customer fields and the user type choice, with no employee ID field', () => {
    expect(el().querySelector('input#name')).toBeTruthy();
    expect(el().querySelector('input#email')).toBeTruthy();
    expect(el().querySelector('input#phone')).toBeTruthy();
    expect(el().querySelector('input#username')).toBeTruthy();
    expect(el().querySelector('input#password')?.getAttribute('type')).toBe('password');
    expect(el().querySelectorAll('input[formcontrolname="userType"]').length).toBe(2);
    expect(el().querySelectorAll('input[formcontrolname="profileType"]').length).toBe(3);
    expect(el().querySelector('input#employeeId')).toBeNull();
  });

  it('shows required errors and sends no request when submitted empty', () => {
    submit();

    expect(el().textContent).toContain('Full name is required.');
    expect(el().textContent).toContain('Email is required.');
    expect(el().textContent).toContain('Username is required.');
    expect(el().textContent).toContain('Password is required.');
    http.expectNone('/api/v1/auth/signup');
  });

  it('rejects an invalid email address', () => {
    fillCustomer();
    component.form.controls.email.setValue('not-an-email');
    submit();

    expect(el().textContent).toContain('Enter a valid email address.');
    http.expectNone('/api/v1/auth/signup');
  });

  it('rejects a phone number that is not in international format', () => {
    fillCustomer();
    component.form.controls.phone.setValue('98765-43210');
    submit();

    expect(el().textContent).toContain('Enter a phone number in international format');
    http.expectNone('/api/v1/auth/signup');
  });

  it('accepts an international phone number', () => {
    fillCustomer();
    component.form.controls.phone.setValue('+919876543210');
    expect(component.form.controls.phone.valid).toBeTrue();
  });

  it('requires a username of at least 4 characters', () => {
    fillCustomer();
    component.form.controls.username.setValue('abc');
    submit();

    expect(el().textContent).toContain('Username must be at least 4 characters.');
    http.expectNone('/api/v1/auth/signup');
  });

  it('requires the confirm password field', () => {
    component.form.controls.confirmPassword.setValue('');
    expect(component.form.controls.confirmPassword.errors?.['required']).toBeTruthy();
  });

  it('flags a confirm password that does not match the password', () => {
    component.form.controls.password.setValue('Pass@1234');
    component.form.controls.confirmPassword.setValue('Pass@1235');
    expect(component.form.controls.confirmPassword.errors?.['mismatch']).toBeTrue();
    component.form.controls.confirmPassword.markAsTouched();
    fixture.detectChanges();
    expect(el().querySelector('#confirm-password-error')?.textContent).toContain('Passwords do not match.');
  });

  it('accepts a confirm password that matches, and re-checks when the password changes', () => {
    component.form.controls.password.setValue('Pass@1234');
    component.form.controls.confirmPassword.setValue('Pass@1234');
    expect(component.form.controls.confirmPassword.valid).toBeTrue();
    component.form.controls.password.setValue('Other@999');
    expect(component.form.controls.confirmPassword.errors?.['mismatch']).toBeTrue();
  });

  it('does not send the confirm password to the API', () => {
    fillCustomer();
    submit();
    const req = http.expectOne('/api/v1/auth/signup');
    expect(req.request.body['confirmPassword']).toBeUndefined();
    req.flush({ userId: 'u1', userType: 'CUSTOMER', username: 'priya.sharma', apiKey: 'k', profileId: 'p1' });
  });

  it('blocks submit when the passwords do not match', () => {
    fillCustomer();
    component.form.controls.confirmPassword.setValue('Different@1');
    submit();
    http.expectNone('/api/v1/auth/signup');
    expect(component.form.controls.confirmPassword.invalid).toBeTrue();
  });

  it('requires a password of at least 8 characters', () => {
    fillCustomer();
    component.form.controls.password.setValue('Pass@1');
    submit();

    expect(el().textContent).toContain('Password must be at least 8 characters.');
    http.expectNone('/api/v1/auth/signup');
  });

  it('rejects a password longer than 72 bytes', () => {
    fillCustomer();
    component.form.controls.password.setValue('a'.repeat(73));
    submit();

    expect(el().textContent).toContain('Password must be at most 72 bytes.');
    http.expectNone('/api/v1/auth/signup');
  });

  /** Submits the customer form and completes the API call, leaving the page on the MFA step. */
  function submitCustomerDetails(): void {
    fillCustomer();
    submit();
    const req = http.expectOne('/api/v1/auth/signup');
    expect(req.request.body).toEqual(customer);
    req.flush({ userId: 'u1', userType: 'CUSTOMER', username: 'priya.sharma', apiKey: 'bp_signup_key', profileId: 'p1' });
    fixture.detectChanges();
  }

  function mfaStep(): MfaVerificationComponent {
    return fixture.debugElement.query(By.directive(MfaVerificationComponent)).componentInstance as MfaVerificationComponent;
  }

  it('creates a customer account, then stores the session and goes home after the MFA code', () => {
    submitCustomerDetails();

    expect(component.step()).toBe('mfa');
    expect(sessionStorage.getItem('bankpilot.session')).toBeNull();
    expect(router.navigateByUrl).not.toHaveBeenCalled();

    mfaStep().form.setValue({ code: TestBed.inject(MfaService).demoCode() ?? '' });
    mfaStep().verify();

    expect(sessionStorage.getItem('bankpilot.session')).toContain('bp_signup_key');
    expect(router.navigateByUrl).toHaveBeenCalledWith('/home');
  });

  it('keeps the chosen profile type on the frontend session without sending it to the API', () => {
    fillCustomer();
    component.form.controls.profileType.setValue('SMALL_BUSINESS');
    submit();

    // The request body is unchanged: the backend does not accept profileType yet.
    const req = http.expectOne('/api/v1/auth/signup');
    expect(req.request.body).toEqual(customer);
    req.flush({ userId: 'u1', userType: 'CUSTOMER', username: 'priya.sharma', apiKey: 'bp_signup_key', profileId: 'p1' });
    fixture.detectChanges();

    mfaStep().form.setValue({ code: TestBed.inject(MfaService).demoCode() ?? '' });
    mfaStep().verify();

    expect(sessionStorage.getItem('bankpilot.session')).toContain('"profileType":"SMALL_BUSINESS"');
  });

  it('requires an employee ID for bank employees and sends it when provided', () => {
    component.form.controls.userType.setValue('BANK_EMPLOYEE');
    fixture.detectChanges();
    expect(el().querySelector('input#employeeId')).toBeTruthy();

    fillCustomer();
    component.form.controls.userType.setValue('BANK_EMPLOYEE');
    submit();
    expect(el().textContent).toContain('Employee ID is required.');
    http.expectNone('/api/v1/auth/signup');

    component.form.controls.employeeId.setValue('EMP-1001');
    submit();
    const req = http.expectOne('/api/v1/auth/signup');
    expect(req.request.body).toEqual({ ...customer, userType: 'BANK_EMPLOYEE', employeeId: 'EMP-1001' });
    req.flush({
      userId: 'u2',
      userType: 'BANK_EMPLOYEE',
      username: 'priya.sharma',
      apiKey: 'bp_emp_key',
      profileId: null,
    });
  });

  it('shows the username-taken message on 409 and keeps the form usable', () => {
    fillCustomer();
    submit();

    http.expectOne('/api/v1/auth/signup').flush(
      { code: 'USERNAME_TAKEN', message: 'Username already exists' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')?.textContent).toContain('That username is already taken.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    expect(component.submitting()).toBeFalse();
  });
});

describe('signUpErrorMessage', () => {
  const httpError = (status: number, body: unknown = null): HttpErrorResponse =>
    new HttpErrorResponse({ status, error: body });

  it('shows the API message for 400 responses', () => {
    expect(signUpErrorMessage(httpError(400, { code: 'BAD_REQUEST', message: 'employeeId is required for BANK_EMPLOYEE' })))
      .toBe('employeeId is required for BANK_EMPLOYEE');
  });

  it('explains when the server cannot be reached', () => {
    expect(signUpErrorMessage(httpError(0))).toContain('could not reach');
  });

  it('falls back to a generic message for other failures', () => {
    expect(signUpErrorMessage(httpError(500))).toContain('Something went wrong');
  });
});

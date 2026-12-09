import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { ApiErrorBody, AuthSession, ProfileType, SignUpRequest, UserType } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { BCRYPT_MAX_PASSWORD_BYTES, passwordWithinBcryptLimit } from '../../core/auth/password.validator';
import { MfaVerificationComponent } from '../mfa/mfa-verification.component';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';

type SignUpField = 'name' | 'email' | 'phone' | 'username' | 'password' | 'confirmPassword' | 'employeeId';

const FIELD_LABELS: Record<SignUpField, string> = {
  name: 'Full name',
  email: 'Email',
  phone: 'Phone number',
  username: 'Username',
  password: 'Password',
  confirmPassword: 'Confirm password',
  employeeId: 'Employee ID',
};

/** The confirm-password value must equal the password. Kept on the control so the error shows under the field. */
function passwordsMatchValidator(control: AbstractControl): ValidationErrors | null {
  const password = control.parent?.get('password')?.value;
  return control.value === password ? null : { mismatch: true };
}

/**
 * International format: "+" followed by 8 to 15 digits (E.164), e.g. +919876543210.
 * The backend only checks that phone is present, so this rule lives on the frontend.
 */
export const PHONE_PATTERN = /^\+[1-9]\d{7,14}$/;

/** Employee ID is mandatory only for bank employees, mirroring the backend rule. */
function employeeIdRequiredForEmployee(control: AbstractControl): ValidationErrors | null {
  const userType = control.parent?.get('userType')?.value;
  const value = (control.value ?? '').toString().trim();
  return userType === 'BANK_EMPLOYEE' && value === '' ? { required: true } : null;
}

/** Maps a failed signup request to a message the user can act on. */
export function signUpErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'We could not reach the Loan360 AI server. Please try again shortly.';
    }
    if (error.status === 409) {
      return 'That username is already taken. Please choose another.';
    }
    if (error.status === 400) {
      const body = error.error as Partial<ApiErrorBody> | null;
      return body?.message ?? 'Please check the details you entered.';
    }
  }
  return 'Something went wrong while creating your account. Please try again.';
}

@Component({
  selector: 'app-signup',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, SiteHeaderComponent, SiteFooterComponent, MfaVerificationComponent],
  templateUrl: './signup.component.html',
})
export class SignupComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly form = this.fb.nonNullable.group({
    userType: this.fb.nonNullable.control<UserType>('CUSTOMER', [Validators.required]),
    profileType: this.fb.nonNullable.control<ProfileType>('INDIVIDUAL'),
    name: ['', [Validators.required, Validators.maxLength(255)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    phone: ['', [Validators.required, Validators.maxLength(255), Validators.pattern(PHONE_PATTERN)]],
    username: ['', [Validators.required, Validators.minLength(4), Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.minLength(8), passwordWithinBcryptLimit]],
    confirmPassword: ['', [Validators.required, passwordsMatchValidator]],
    employeeId: ['', [employeeIdRequiredForEmployee, Validators.maxLength(255)]],
  });

  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly passwordMaxBytes = BCRYPT_MAX_PASSWORD_BYTES;
  /** 'details' = signup form; 'mfa' = one-time code step. */
  readonly step = signal<'details' | 'mfa'>('details');
  private pendingSession: AuthSession | null = null;

  onMfaVerified(): void {
    if (this.pendingSession) {
      this.auth.startSession(this.pendingSession);
      this.pendingSession = null;
    }
    this.router.navigateByUrl('/home');
  }

  backToDetails(): void {
    this.pendingSession = null;
    this.errorMessage.set(null);
    this.step.set('details');
  }

  constructor() {
    // Re-check the employee ID rule whenever the user type changes.
    this.form.controls.userType.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.form.controls.employeeId.updateValueAndValidity());

    // Re-check the confirm-password match whenever the password changes.
    this.form.controls.password.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.form.controls.confirmPassword.updateValueAndValidity());
  }

  get isEmployee(): boolean {
    return this.form.controls.userType.value === 'BANK_EMPLOYEE';
  }

  /** First applicable validation message for a field, shown only after the field has been touched. */
  error(field: SignUpField): string | null {
    const control = this.form.controls[field];
    if (!control.touched || !control.errors) {
      return null;
    }
    const label = FIELD_LABELS[field];
    const errors = control.errors;
    if (errors['required']) return `${label} is required.`;
    if (errors['email']) return 'Enter a valid email address.';
    if (errors['pattern']) return 'Enter a phone number in international format, for example +919876543210.';
    if (errors['minlength']) {
      const min = errors['minlength'].requiredLength;
      return `${label} must be at least ${min} characters.`;
    }
    if (errors['maxlength']) return `${label} must be at most 255 characters.`;
    if (errors['passwordTooLong']) return `Password must be at most ${this.passwordMaxBytes} bytes.`;
    if (errors['mismatch']) return 'Passwords do not match.';
    return `${label} is invalid.`;
  }

  submit(): void {
    if (this.submitting()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const request: SignUpRequest = {
      userType: raw.userType,
      name: raw.name.trim(),
      email: raw.email.trim(),
      phone: raw.phone.trim(),
      username: raw.username,
      password: raw.password,
      ...(raw.userType === 'BANK_EMPLOYEE' ? { employeeId: raw.employeeId.trim() } : {}),
    };

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.auth.signUp(request).subscribe({
      next: (session) => {
        // Account created: hold the session until the MFA code is entered. Profile type stays on the frontend.
        this.pendingSession = {
          ...session,
          ...(raw.userType === 'CUSTOMER' ? { profileType: raw.profileType } : {}),
        };
        this.submitting.set(false);
        this.step.set('mfa');
      },
      error: (error: unknown) => {
        this.errorMessage.set(signUpErrorMessage(error));
        this.submitting.set(false);
      },
    });
  }
}

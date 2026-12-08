import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { ApiErrorBody, AuthSession } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { passwordWithinBcryptLimit } from '../../core/auth/password.validator';
import { MfaVerificationComponent } from '../mfa/mfa-verification.component';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';

/** Maps a failed login request to a message the customer can act on. */
export function loginErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'We could not reach the Loan360 AI server. Please try again shortly.';
    }
    if (error.status === 401) {
      return 'Invalid username or password.';
    }
    if (error.status === 400) {
      const body = error.error as Partial<ApiErrorBody> | null;
      return body?.message ?? 'Please check the details you entered.';
    }
  }
  return 'Something went wrong while signing you in. Please try again.';
}

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, SiteHeaderComponent, SiteFooterComponent, MfaVerificationComponent],
  templateUrl: './login.component.html',
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly form = this.fb.nonNullable.group({
    username: ['', [Validators.required]],
    password: ['', [Validators.required, passwordWithinBcryptLimit]],
  });

  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  /** 'credentials' = username and password form; 'mfa' = one-time code step. */
  readonly step = signal<'credentials' | 'mfa'>('credentials');
  private pendingSession: AuthSession | null = null;

  submit(): void {
    if (this.submitting()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.auth.login(this.form.getRawValue()).subscribe({
      next: (session) => {
        // Password accepted: hold the session until the MFA code is entered.
        this.pendingSession = session;
        this.submitting.set(false);
        this.step.set('mfa');
      },
      error: (error: unknown) => {
        this.errorMessage.set(loginErrorMessage(error));
        this.submitting.set(false);
      },
    });
  }

  onMfaVerified(): void {
    if (this.pendingSession) {
      this.auth.startSession(this.pendingSession);
      this.pendingSession = null;
    }
    this.router.navigateByUrl('/home');
  }

  backToCredentials(): void {
    this.pendingSession = null;
    this.errorMessage.set(null);
    this.step.set('credentials');
  }
}

import { Component, OnDestroy, OnInit, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { MfaService } from '../../core/auth/mfa.service';

/** Second step of login and signup: the user enters the one-time code. Emits `verified` on success. */
@Component({
  selector: 'app-mfa-verification',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './mfa-verification.component.html',
})
export class MfaVerificationComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly mfa = inject(MfaService);

  readonly verified = output<void>();
  readonly demoCode = this.mfa.demoCode;
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });

  ngOnInit(): void {
    this.mfa.issue();
  }

  verify(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Enter the 6-digit code shown above.');
      return;
    }
    if (this.mfa.verify(this.form.controls.code.value)) {
      this.errorMessage.set(null);
      this.verified.emit();
    } else {
      this.errorMessage.set('Incorrect code. Please try again.');
    }
  }

  resend(): void {
    this.mfa.issue();
    this.form.reset();
    this.errorMessage.set(null);
  }

  ngOnDestroy(): void {
    this.mfa.clear();
  }
}

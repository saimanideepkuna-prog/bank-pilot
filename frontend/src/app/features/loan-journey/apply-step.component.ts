import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { LoanApiService } from '../../core/loan/loan-api.service';
import { CreateLoanApplicationRequest } from '../../core/loan/loan.models';
import { RupeeInputDirective } from '../../core/loan/rupee-input.directive';
import { RupeesPipe, formatRupees } from '../../core/loan/rupees';
import { apiErrorMessage } from './api-error-message';
import { LoanJourneyStore } from './loan-journey.store';
import { moneyError, moneyValidator } from './money.validator';

export const MAX_TENURE_MONTHS = 360;

/** Step 3: create a DRAFT application, pre-filled from the guidance (POST /loan-applications). */
@Component({
  selector: 'app-apply-step',
  standalone: true,
  imports: [ReactiveFormsModule, RupeeInputDirective, RupeesPipe, DatePipe],
  template: `
    @if (store.analysis(); as analysis) {
      <h2 class="h5 fw-bold mb-1">Start your application</h2>
      <p class="text-secondary mb-4">
        We pre-filled the details from your guidance for <strong>{{ analysis.suggestedProduct.name }}</strong>. Check
        them and create your draft application.
      </p>

      @if (store.application(); as app) {
        <div class="alert alert-success" role="status">
          Your application is created as <strong>{{ app.status }}</strong>. It is not submitted yet.
        </div>
        <dl class="row bp-details mb-4">
          <dt class="col-sm-4">Application ID</dt>
          <dd class="col-sm-8 text-break"><code>{{ app.applicationId }}</code></dd>
          <dt class="col-sm-4">Product</dt>
          <dd class="col-sm-8">{{ analysis.suggestedProduct.name }} ({{ app.productId }})</dd>
          <dt class="col-sm-4">Amount</dt>
          <dd class="col-sm-8">{{ app.requestedAmount | rupees: 2 }}</dd>
          <dt class="col-sm-4">Tenure</dt>
          <dd class="col-sm-8">{{ app.tenureMonths }} months</dd>
          @if (app.purpose) {
            <dt class="col-sm-4">Purpose</dt>
            <dd class="col-sm-8">{{ app.purpose }}</dd>
          }
          <dt class="col-sm-4">Created</dt>
          <dd class="col-sm-8">{{ app.createdAt | date: 'medium' }}</dd>
        </dl>
        <button type="button" class="btn btn-primary px-4" (click)="store.next()">Continue to documents</button>
      } @else {
        <form [formGroup]="form" (ngSubmit)="create()" novalidate>
          <div class="row g-3 mb-3">
            <div class="col-md-6">
              <label for="app-amount" class="form-label">Loan amount</label>
              <input
                id="app-amount"
                type="text"
                class="form-control"
                appRupeeInput
                formControlName="requestedAmount"
                [class.is-invalid]="amountMessage() !== null"
              />
              @if (amountMessage(); as message) {
                <div class="invalid-feedback d-block">{{ message }}</div>
              } @else if (rangeHint()) {
                <div class="form-text">{{ rangeHint() }}</div>
              }
            </div>
            <div class="col-md-6">
              <label for="app-tenure" class="form-label">Tenure (months)</label>
              <input
                id="app-tenure"
                type="number"
                inputmode="numeric"
                class="form-control"
                formControlName="tenureMonths"
                [class.is-invalid]="tenureMessage() !== null"
              />
              @if (tenureMessage(); as message) {
                <div class="invalid-feedback d-block">{{ message }}</div>
              } @else {
                <div class="form-text">Whole months, from 1 to {{ maxTenure }}.</div>
              }
            </div>
          </div>

          <div class="mb-3">
            <label for="app-purpose" class="form-label">Purpose (optional)</label>
            <input
              id="app-purpose"
              type="text"
              class="form-control"
              formControlName="purpose"
              maxlength="255"
              [class.is-invalid]="form.controls.purpose.touched && form.controls.purpose.invalid"
            />
            @if (form.controls.purpose.touched && form.controls.purpose.invalid) {
              <div class="invalid-feedback d-block">Purpose must be at most 255 characters.</div>
            }
          </div>

          @if (errorMessage(); as message) {
            <div class="alert alert-danger py-2" role="alert">{{ message }}</div>
          }

          <button type="submit" class="btn btn-primary px-4" [disabled]="loading()">
            {{ loading() ? 'Creating…' : 'Create application' }}
          </button>
        </form>
      }
    } @else {
      <p class="text-secondary">Get guidance first so we can pre-fill your application.</p>
    }
  `,
})
export class ApplyStepComponent {
  protected readonly store = inject(LoanJourneyStore);
  private readonly api = inject(LoanApiService);
  private readonly fb = inject(FormBuilder);

  readonly maxTenure = MAX_TENURE_MONTHS;
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.group({
    requestedAmount: [
      this.defaultAmount(),
      [Validators.required, moneyValidator, (c: AbstractControl) => this.withinProductRange(c)],
    ],
    tenureMonths: [
      this.store.analysis()?.estimatedOffer?.tenureMonths ?? (null as number | null),
      [Validators.required, Validators.min(1), Validators.max(MAX_TENURE_MONTHS), wholeNumber],
    ],
    purpose: [this.store.needInput()?.description ?? '', [Validators.maxLength(255)]],
  });

  rangeHint(): string | null {
    const product = this.store.analysis()?.suggestedProduct;
    if (product?.minAmount === undefined || product?.maxAmount === undefined) return null;
    return `This product offers between ${formatRupees(product.minAmount)} and ${formatRupees(product.maxAmount)}.`;
  }

  amountMessage(): string | null {
    const control = this.form.controls.requestedAmount;
    if (control.touched && control.errors?.['range']) {
      return control.errors['range'] as string;
    }
    return moneyError(control, 'Loan amount');
  }

  tenureMessage(): string | null {
    const control = this.form.controls.tenureMonths;
    if (!control.touched || !control.errors) return null;
    if (control.errors['required']) return 'Tenure is required.';
    if (control.errors['whole']) return 'Tenure must be a whole number of months.';
    return `Tenure must be between 1 and ${MAX_TENURE_MONTHS} months.`;
  }

  create(): void {
    this.form.markAllAsTouched();
    const profile = this.store.profile();
    const analysis = this.store.analysis();
    if (this.form.invalid || !profile || !analysis || this.store.application()) {
      return;
    }
    const value = this.form.getRawValue();
    const purpose = (value.purpose ?? '').trim();
    const request: CreateLoanApplicationRequest = {
      profileId: profile.profileId,
      productId: analysis.suggestedProduct.productId,
      requestedAmount: Number(value.requestedAmount),
      tenureMonths: Number(value.tenureMonths),
      ...(purpose ? { purpose } : {}),
    };

    this.loading.set(true);
    this.errorMessage.set(null);
    this.api.createApplication(request).subscribe({
      next: (application) => {
        this.store.application.set(application);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(apiErrorMessage(error, 'We could not create your application. Please try again.'));
        this.loading.set(false);
      },
    });
  }

  private defaultAmount(): number | null {
    return this.store.analysis()?.estimatedOffer?.amount ?? this.store.needInput()?.requestedAmount ?? null;
  }

  /** Flags amounts outside the suggested product's range, when the analysis includes it. */
  private withinProductRange(control: AbstractControl): ValidationErrors | null {
    const product = this.store.analysis()?.suggestedProduct;
    const value = control.value;
    if (!product || value === null || value === '' || Number.isNaN(Number(value))) return null;
    if (product.minAmount !== undefined && Number(value) < product.minAmount) {
      return { range: `Amount must be at least ${formatRupees(product.minAmount)} for this product.` };
    }
    if (product.maxAmount !== undefined && Number(value) > product.maxAmount) {
      return { range: `Amount must be at most ${formatRupees(product.maxAmount)} for this product.` };
    }
    return null;
  }
}

function wholeNumber(control: AbstractControl): ValidationErrors | null {
  const value = control.value;
  if (value === null || value === '') return null;
  return Number.isInteger(Number(value)) ? null : { whole: true };
}

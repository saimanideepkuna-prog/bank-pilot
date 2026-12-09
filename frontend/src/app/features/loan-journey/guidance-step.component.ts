import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { LoanApiService } from '../../core/loan/loan-api.service';
import {
  AnalyzeNeedRequest,
  DOCUMENT_LABELS,
  ELIGIBILITY_LABELS,
  Eligibility,
  LOAN_CATEGORY_LABELS,
} from '../../core/loan/loan.models';
import { RupeeInputDirective } from '../../core/loan/rupee-input.directive';
import { RupeesPipe } from '../../core/loan/rupees';
import { apiErrorMessage } from './api-error-message';
import { LoanJourneyStore } from './loan-journey.store';
import { moneyError, moneyValidator } from './money.validator';

/** The demo journey: Priya needs a home renovation loan (docs/flow.md). */
const DEMO_NEED = {
  description: 'I need funds for a home renovation',
  monthlyIncome: 85000,
  requestedAmount: 800000,
};

/** Step 2: describe the need and get a suggested product, documents and eligibility (POST /loan-needs/analyze). */
@Component({
  selector: 'app-guidance-step',
  standalone: true,
  imports: [ReactiveFormsModule, RupeeInputDirective, RupeesPipe],
  template: `
    <h2 class="h5 fw-bold mb-1">Tell us what you need</h2>
    <p class="text-secondary mb-3">
      Describe your need in your own words. We suggest a loan product, the documents you will need and how likely you
      are to be eligible.
    </p>

    @if (locked()) {
      <div class="alert alert-info py-2" role="status">
        An application is already started from this guidance. Use “Start over” to begin a new one.
      </div>
    }

    <form [formGroup]="form" (ngSubmit)="analyze()" novalidate class="mb-4">
      <div class="mb-3">
        <label for="need-description" class="form-label">Describe your need</label>
        <textarea
          id="need-description"
          class="form-control"
          rows="3"
          formControlName="description"
          maxlength="2000"
          [class.is-invalid]="invalid('description')"
          aria-describedby="need-description-error"
        ></textarea>
        @if (invalid('description')) {
          <div id="need-description-error" class="invalid-feedback d-block">Describe your need to continue.</div>
        }
      </div>

      <div class="row g-3 mb-3">
        <div class="col-sm-6">
          <label for="need-income" class="form-label">Monthly income (optional)</label>
          <input
            id="need-income"
            type="text"
            class="form-control"
            appRupeeInput
            formControlName="monthlyIncome"
            [class.is-invalid]="moneyMessage('monthlyIncome', 'Monthly income') !== null"
          />
          @if (moneyMessage('monthlyIncome', 'Monthly income'); as message) {
            <div class="invalid-feedback d-block">{{ message }}</div>
          }
        </div>
        <div class="col-sm-6">
          <label for="need-amount" class="form-label">Amount you need (optional)</label>
          <input
            id="need-amount"
            type="text"
            class="form-control"
            appRupeeInput
            formControlName="requestedAmount"
            [class.is-invalid]="moneyMessage('requestedAmount', 'Requested amount') !== null"
          />
          @if (moneyMessage('requestedAmount', 'Requested amount'); as message) {
            <div class="invalid-feedback d-block">{{ message }}</div>
          }
        </div>
      </div>

      @if (errorMessage(); as message) {
        <div class="alert alert-danger py-2" role="alert">{{ message }}</div>
      }

      <div class="d-flex flex-wrap gap-2">
        <button type="submit" class="btn btn-primary px-4" [disabled]="loading() || locked()">
          {{ loading() ? 'Analysing…' : 'Get guidance' }}
        </button>
        <button type="button" class="btn btn-outline-secondary" (click)="fillDemo()" [disabled]="locked()">
          Use Priya’s example
        </button>
      </div>
    </form>

    @if (store.analysis(); as analysis) {
      <section class="bp-result" aria-labelledby="analysis-title">
        <h3 id="analysis-title" class="h6 fw-bold text-uppercase text-secondary mb-3">Our suggestion</h3>

        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <span class="fs-5 fw-bold">{{ analysis.suggestedProduct.name }}</span>
          <span class="badge text-bg-light border">{{ categoryLabel(analysis.suggestedCategory) }} loan</span>
          <span class="badge" [class]="eligibilityClass(analysis.eligibility)">
            {{ eligibilityLabel(analysis.eligibility) }}
          </span>
        </div>

        @if (analysis.estimatedOffer; as offer) {
          <div class="row g-3 my-1">
            <div class="col-6 col-md-3">
              <div class="bp-stat-label">Offer amount</div>
              <div class="bp-stat">{{ offer.amount | rupees }}</div>
            </div>
            <div class="col-6 col-md-3">
              <div class="bp-stat-label">Interest rate</div>
              <div class="bp-stat">{{ offer.interestRate }}% p.a.</div>
            </div>
            <div class="col-6 col-md-3">
              <div class="bp-stat-label">Tenure</div>
              <div class="bp-stat">{{ offer.tenureMonths }} months</div>
            </div>
            <div class="col-6 col-md-3">
              <div class="bp-stat-label">Estimated EMI</div>
              <div class="bp-stat">{{ offer.emi | rupees }}</div>
            </div>
          </div>
        }

        <h4 class="h6 fw-bold mt-4">Why this suggestion</h4>
        <ul class="mb-3">
          @for (reason of analysis.reasons; track reason) {
            <li>{{ reason }}</li>
          }
        </ul>

        <h4 class="h6 fw-bold">Documents you will need</h4>
        <ul class="list-inline mb-4">
          @for (doc of analysis.requiredDocuments; track doc) {
            <li class="list-inline-item"><span class="badge text-bg-light border">{{ documentLabel(doc) }}</span></li>
          }
        </ul>

        <button type="button" class="btn btn-primary px-4" (click)="store.next()">Continue to apply</button>
      </section>
    }
  `,
})
export class GuidanceStepComponent {
  protected readonly store = inject(LoanJourneyStore);
  private readonly api = inject(LoanApiService);
  private readonly fb = inject(FormBuilder);

  readonly form = this.fb.group({
    description: [this.store.needInput()?.description ?? '', [Validators.required, Validators.maxLength(2000)]],
    monthlyIncome: [this.store.needInput()?.monthlyIncome ?? (null as number | null), [moneyValidator]],
    requestedAmount: [this.store.needInput()?.requestedAmount ?? (null as number | null), [moneyValidator]],
  });

  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  /** Once an application exists the analysis behind it must not change. */
  locked(): boolean {
    return this.store.application() !== null;
  }

  invalid(field: 'description'): boolean {
    const control = this.form.controls[field];
    return control.touched && control.invalid;
  }

  moneyMessage(field: 'monthlyIncome' | 'requestedAmount', label: string): string | null {
    return moneyError(this.form.controls[field], label);
  }

  fillDemo(): void {
    this.form.setValue(DEMO_NEED);
    this.form.markAsUntouched();
  }

  analyze(): void {
    this.form.markAllAsTouched();
    const profile = this.store.profile();
    if (this.form.invalid || !profile || this.locked()) {
      return;
    }
    const value = this.form.getRawValue();
    const request: AnalyzeNeedRequest = {
      profileId: profile.profileId,
      description: (value.description ?? '').trim(),
      ...(value.monthlyIncome ? { monthlyIncome: Number(value.monthlyIncome) } : {}),
      ...(value.requestedAmount ? { requestedAmount: Number(value.requestedAmount) } : {}),
    };
    if (!request.description) {
      this.form.controls.description.setErrors({ required: true });
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);
    this.api.analyzeNeed(request).subscribe({
      next: (analysis) => {
        this.store.needInput.set({
          description: request.description,
          monthlyIncome: request.monthlyIncome,
          requestedAmount: request.requestedAmount,
        });
        this.store.analysis.set(analysis);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(apiErrorMessage(error, 'We could not analyse your need. Please try again.'));
        this.loading.set(false);
      },
    });
  }

  categoryLabel = (category: keyof typeof LOAN_CATEGORY_LABELS): string => LOAN_CATEGORY_LABELS[category];
  documentLabel = (type: keyof typeof DOCUMENT_LABELS): string => DOCUMENT_LABELS[type];
  eligibilityLabel = (eligibility: Eligibility): string => ELIGIBILITY_LABELS[eligibility];

  eligibilityClass(eligibility: Eligibility): string {
    const classes: Record<Eligibility, string> = {
      LIKELY_ELIGIBLE: 'text-bg-success',
      MAYBE_ELIGIBLE: 'text-bg-warning',
      NOT_ELIGIBLE: 'text-bg-danger',
    };
    return classes[eligibility];
  }
}

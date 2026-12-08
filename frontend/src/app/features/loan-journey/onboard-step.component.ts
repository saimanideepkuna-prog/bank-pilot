import { Component, OnInit, inject, signal } from '@angular/core';

import { AuthService } from '../../core/auth/auth.service';
import { LoanApiService } from '../../core/loan/loan-api.service';
import { apiErrorMessage } from './api-error-message';
import { LoanJourneyStore } from './loan-journey.store';

/** Step 1: shows the signed-in customer and their profile (GET /profiles/{profileId}). */
@Component({
  selector: 'app-onboard-step',
  standalone: true,
  template: `
    <h2 class="h5 fw-bold mb-1">Welcome aboard</h2>
    <p class="text-secondary mb-4">Your Loan360 AI account is ready. Here is the profile your application will use.</p>

    @if (!profileId) {
      <div class="alert alert-warning" role="alert">
        Loan applications are for customers. This account has no customer profile, so it cannot start an application.
      </div>
    } @else if (loading()) {
      <p class="text-secondary" role="status">Loading your profile…</p>
    } @else if (errorMessage()) {
      <div class="alert alert-danger" role="alert">{{ errorMessage() }}</div>
      <button type="button" class="btn btn-outline-primary" (click)="load()">Try again</button>
    } @else {
     @if (store.profile(); as profile) {
      <dl class="row bp-details mb-4">
        <dt class="col-sm-4">Name</dt>
        <dd class="col-sm-8">{{ profile.name }}</dd>
        <dt class="col-sm-4">Email</dt>
        <dd class="col-sm-8">{{ profile.email }}</dd>
        <dt class="col-sm-4">Phone</dt>
        <dd class="col-sm-8">{{ profile.phone }}</dd>
        <dt class="col-sm-4">Profile type</dt>
        <dd class="col-sm-8">{{ profileTypeLabel(profile.profileType) }}</dd>
        <dt class="col-sm-4">Customer tier</dt>
        <dd class="col-sm-8">
          <span class="badge" [class]="profile.tier === 'PREMIUM' ? 'text-bg-warning' : 'text-bg-secondary'">
            {{ profile.tier === 'PREMIUM' ? 'Premium' : 'Standard' }}
          </span>
        </dd>
        <dt class="col-sm-4">Profile ID</dt>
        <dd class="col-sm-8 text-break"><code>{{ profile.profileId }}</code></dd>
        <dt class="col-sm-4">API key</dt>
        <dd class="col-sm-8">Issued for this session (sent as <code>x-api-key</code> on every request)</dd>
      </dl>

      <button type="button" class="btn btn-primary px-4" (click)="store.next()">Continue to guidance</button>
     }
    }
  `,
})
export class OnboardStepComponent implements OnInit {
  protected readonly store = inject(LoanJourneyStore);
  private readonly api = inject(LoanApiService);
  private readonly auth = inject(AuthService);

  readonly profileId = this.auth.session()?.profileId ?? null;
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    if (this.profileId && !this.store.profile()) {
      this.load();
    }
  }

  load(): void {
    if (!this.profileId) return;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.api.getProfile(this.profileId).subscribe({
      next: (profile) => {
        this.store.profile.set(profile);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(apiErrorMessage(error, 'We could not load your profile. Please try again.'));
        this.loading.set(false);
      },
    });
  }

  profileTypeLabel(type: string): string {
    const labels: Record<string, string> = {
      INDIVIDUAL: 'Individual',
      JOINT: 'Joint account holder',
      SMALL_BUSINESS: 'Small business',
    };
    return labels[type] ?? type;
  }
}

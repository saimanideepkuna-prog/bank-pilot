import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';
import { ApplyStepComponent } from './apply-step.component';
import { DocumentsStepComponent } from './documents-step.component';
import { GuidanceStepComponent } from './guidance-step.component';
import { JOURNEY_STEPS, LoanJourneyStore } from './loan-journey.store';
import { OnboardStepComponent } from './onboard-step.component';
import { SubmitStepComponent } from './submit-step.component';

/** Step-by-step loan journey: Onboard, Guidance, Apply, Documents, Submit (docs/flow.md, acts 1 to 6). */
@Component({
  selector: 'app-loan-journey',
  standalone: true,
  imports: [
    RouterLink,
    SiteHeaderComponent,
    SiteFooterComponent,
    OnboardStepComponent,
    GuidanceStepComponent,
    ApplyStepComponent,
    DocumentsStepComponent,
    SubmitStepComponent,
  ],
  providers: [LoanJourneyStore],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h1 class="h3 fw-bold mb-0">Apply for a loan</h1>
          <div class="d-flex gap-2">
            <a routerLink="/home" class="btn btn-outline-secondary btn-sm">Back to home</a>
            <button type="button" class="btn btn-outline-secondary btn-sm" (click)="startOver()">Start over</button>
            <button type="button" class="btn btn-outline-primary btn-sm" (click)="signOut()">Sign out</button>
          </div>
        </div>

        <nav aria-label="Loan application progress" class="mb-4">
          <ol class="bp-stepper">
            @for (item of steps; track item.step) {
              <li
                class="bp-step"
                [class.is-current]="store.currentStep() === item.step"
                [class.is-complete]="store.isComplete(item.step)"
                [attr.aria-current]="store.currentStep() === item.step ? 'step' : null"
              >
                <button
                  type="button"
                  class="bp-step-button"
                  [disabled]="!store.canOpen(item.step)"
                  (click)="store.goTo(item.step)"
                >
                  <span class="bp-step-number" aria-hidden="true">{{ store.isComplete(item.step) ? '✓' : item.step }}</span>
                  <span class="bp-step-text">
                    <span class="bp-step-label">{{ item.label }}</span>
                    <span class="bp-step-hint d-none d-md-block">{{ item.hint }}</span>
                  </span>
                </button>
              </li>
            }
          </ol>
        </nav>

        <section class="card bp-card p-4 p-md-5">
          @switch (store.currentStep()) {
            @case (1) {
              <app-onboard-step />
            }
            @case (2) {
              <app-guidance-step />
            }
            @case (3) {
              <app-apply-step />
            }
            @case (4) {
              <app-documents-step />
            }
            @case (5) {
              <app-submit-step />
            }
          }

          @if (store.currentStep() > 1) {
            <hr class="my-4" />
            <button type="button" class="btn btn-link p-0" (click)="store.back()">← Back</button>
          }
        </section>
      </div>
    </main>

    <app-site-footer />
  `,
})
export class LoanJourneyComponent {
  readonly store = inject(LoanJourneyStore);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly steps = JOURNEY_STEPS;

  startOver(): void {
    this.store.reset();
  }

  signOut(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}

import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';
import { BOOKING_STEPS, BookingStore } from './booking.store';
import { BranchSearchStepComponent } from './branch-search-step.component';
import { OfficerSelectionStepComponent } from './officer-selection-step.component';
import { BookingDetailsStepComponent } from './booking-details-step.component';
import { ConfirmationStepComponent } from './confirmation-step.component';

@Component({
  selector: 'app-booking',
  standalone: true,
  imports: [
    RouterLink,
    SiteHeaderComponent,
    SiteFooterComponent,
    BranchSearchStepComponent,
    OfficerSelectionStepComponent,
    BookingDetailsStepComponent,
    ConfirmationStepComponent,
  ],
  providers: [BookingStore],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="row mb-4">
          <div class="col">
            <h1 class="h3 fw-bold mb-3">Book a Consultation</h1>
            <p class="text-secondary mb-0">
              Find a nearby branch, select a loan officer, and schedule your consultation.
            </p>
          </div>
        </div>

        <!-- Stepper -->
        <div class="bp-stepper mb-4">
          @for (item of steps; track item.step) {
            <div
              class="bp-step"
              [class.bp-step--active]="store.currentStep() === item.step"
              [class.bp-step--complete]="store.isComplete(item.step)"
              [class.bp-step--reachable]="store.canOpen(item.step)"
              (click)="store.goTo(item.step)"
            >
              <div class="bp-step__number">{{ item.step }}</div>
              <div class="bp-step__label">
                <div class="fw-bold">{{ item.label }}</div>
                <small class="text-muted">{{ item.hint }}</small>
              </div>
            </div>
          }
        </div>

        <!-- Step Content -->
        @switch (store.currentStep()) {
          @case (1) {
            <app-branch-search-step />
          }
          @case (2) {
            <app-officer-selection-step />
          }
          @case (3) {
            <app-booking-details-step />
          }
          @case (4) {
            <app-confirmation-step />
          }
        }
      </div>
    </main>

    <app-site-footer />
  `,
})
export class BookingComponent {
  readonly store = inject(BookingStore);
  readonly steps = BOOKING_STEPS;
}

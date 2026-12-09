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
  styles: [`
    .arrow-tabs {
      display: flex;
      justify-content: space-between;
      margin-bottom: 2rem;
      overflow-x: auto;
    }

    .arrow-tab {
      flex: 1;
      position: relative;
      background: #e9ecef;
      color: #6c757d;
      padding: 1rem 1.5rem;
      text-align: center;
      cursor: pointer;
      transition: all 0.3s ease;
      min-height: 80px;
      display: flex;
      flex-direction: column;
      justify-content: center;
      border: 2px solid transparent;
    }

    .arrow-tab:not(:last-child)::after {
      content: '';
      position: absolute;
      right: -20px;
      top: 0;
      width: 0;
      height: 0;
      border-top: 40px solid transparent;
      border-bottom: 40px solid transparent;
      border-left: 20px solid #e9ecef;
      z-index: 2;
      transition: border-left-color 0.3s ease;
    }

    .arrow-tab:not(:first-child) {
      margin-left: 20px;
    }

    .arrow-tab--active {
      background: #0d6efd;
      color: white;
      border-color: #0d6efd;
      font-weight: 600;
    }

    .arrow-tab--active:not(:last-child)::after {
      border-left-color: #0d6efd;
    }

    .arrow-tab--complete {
      background: #198754;
      color: white;
      border-color: #198754;
    }

    .arrow-tab--complete:not(:last-child)::after {
      border-left-color: #198754;
    }

    .arrow-tab--reachable:not(.arrow-tab--active):not(.arrow-tab--complete):hover {
      background: #dee2e6;
    }

    .arrow-tab--reachable:not(.arrow-tab--active):not(.arrow-tab--complete):hover:not(:last-child)::after {
      border-left-color: #dee2e6;
    }

    .arrow-tab:not(.arrow-tab--reachable) {
      cursor: not-allowed;
      opacity: 0.6;
    }

    .arrow-tab__number {
      font-size: 1.25rem;
      font-weight: bold;
      margin-bottom: 0.25rem;
    }

    .arrow-tab__label {
      font-size: 0.875rem;
      font-weight: 600;
    }

    .arrow-tab__hint {
      font-size: 0.75rem;
      opacity: 0.9;
      font-weight: normal;
    }

    @media (max-width: 768px) {
      .arrow-tab {
        min-width: 120px;
        padding: 0.75rem 1rem;
      }

      .arrow-tab__label {
        font-size: 0.75rem;
      }

      .arrow-tab__hint {
        display: none;
      }
    }
  `],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="row mb-4">
          <div class="col">
            <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
              <h1 class="h3 fw-bold mb-0">Book a Consultation</h1>
              <a routerLink="/home" class="btn btn-outline-secondary btn-sm">Back to home</a>
            </div>
            <p class="text-secondary mb-0">
              Follow these 4 simple steps to schedule your consultation with a loan officer.
            </p>
          </div>
        </div>

        <!-- Arrow Tabs -->
        <div class="arrow-tabs">
          @for (item of steps; track item.step) {
            <div
              class="arrow-tab"
              [class.arrow-tab--active]="store.currentStep() === item.step"
              [class.arrow-tab--complete]="store.isComplete(item.step)"
              [class.arrow-tab--reachable]="store.canOpen(item.step)"
              (click)="store.goTo(item.step)"
            >
              <div class="arrow-tab__number">{{ item.step }}</div>
              <div class="arrow-tab__label">{{ item.label }}</div>
              <div class="arrow-tab__hint">{{ item.hint }}</div>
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

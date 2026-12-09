import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';

import { CONSULTATION_MODE_LABELS } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';

@Component({
  selector: 'app-confirmation-step',
  standalone: true,
  imports: [],
  template: `
    <div class="card bp-card p-4">
      <div class="text-center mb-4">
        <div class="display-1 text-success mb-3">✓</div>
        <h2 class="h3 mb-2">Booking Confirmed!</h2>
        <p class="text-muted">Your consultation has been successfully scheduled.</p>
      </div>

      @if (store.booking(); as booking) {
        <div class="card bg-light mb-4">
          <div class="card-body">
            <h3 class="h5 mb-3">Booking Details</h3>
            <dl class="row mb-0">
              <dt class="col-sm-4">Booking ID:</dt>
              <dd class="col-sm-8"><code>{{ booking.bookingId }}</code></dd>

              <dt class="col-sm-4">Status:</dt>
              <dd class="col-sm-8">
                <span class="badge bg-success">{{ booking.status }}</span>
              </dd>

              <dt class="col-sm-4">Mode:</dt>
              <dd class="col-sm-8">{{ modeLabel(booking.mode) }}</dd>

              <dt class="col-sm-4">Time Slot:</dt>
              <dd class="col-sm-8">{{ formatSlot(booking.slotStart) }}</dd>

              @if (booking.topic) {
                <dt class="col-sm-4">Topic:</dt>
                <dd class="col-sm-8">{{ booking.topic }}</dd>
              }

              @if (booking.mode === 'VIDEO' && booking.meetingLink) {
                <dt class="col-sm-4">Meeting Link:</dt>
                <dd class="col-sm-8">
                  <a [href]="booking.meetingLink" target="_blank" class="btn btn-sm btn-primary">
                    Join Video Consultation
                  </a>
                </dd>
              }

              @if (booking.mode === 'BRANCH_VISIT' && booking.branchId) {
                <dt class="col-sm-4">Branch:</dt>
                <dd class="col-sm-8">
                  @if (store.selectedBranch(); as branch) {
                    <strong>{{ branch.name }}</strong><br />
                    <small>{{ branch.address }}</small>
                  } @else {
                    {{ booking.branchId }}
                  }
                </dd>
              }
            </dl>
          </div>
        </div>

        @if (store.selectedOfficer(); as officer) {
          <div class="card bg-light mb-4">
            <div class="card-body">
              <h3 class="h5 mb-3">Officer Details</h3>
              <p class="mb-1"><strong>{{ officer.name }}</strong></p>
              <p class="mb-1 text-muted">{{ officer.role }}</p>
              <p class="mb-1">Email: {{ officer.email }}</p>
              <p class="mb-0">Phone: {{ officer.phone }}</p>
            </div>
          </div>
        }

        <div class="alert alert-info">
          <strong>What's next?</strong> You will receive a confirmation email and SMS with the meeting details.
          Please join the consultation at the scheduled time.
        </div>
      }

      <div class="d-flex gap-2 justify-content-center">
        <button type="button" class="btn btn-primary" (click)="goHome()">
          Back to Home
        </button>
        <button type="button" class="btn btn-outline-secondary" (click)="bookAnother()">
          Book Another Consultation
        </button>
      </div>
    </div>
  `,
})
export class ConfirmationStepComponent {
  readonly store = inject(BookingStore);
  private readonly router = inject(Router);

  modeLabel(mode: string): string {
    return CONSULTATION_MODE_LABELS[mode as keyof typeof CONSULTATION_MODE_LABELS] || mode;
  }

  formatSlot(slot: string): string {
    try {
      const date = new Date(slot);
      return date.toLocaleString('en-US', {
        dateStyle: 'full',
        timeStyle: 'short',
      });
    } catch {
      return slot;
    }
  }

  goHome(): void {
    this.router.navigate(['/home']);
  }

  bookAnother(): void {
    this.store.reset();
  }
}

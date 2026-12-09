import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { CommonModule } from '@angular/common';

import { AuthService } from '../../core/auth/auth.service';
import { BookingApiService } from '../../core/booking/booking-api.service';
import { CONSULTATION_MODE_LABELS, ConsultationMode } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';

@Component({
  selector: 'app-booking-details-step',
  standalone: true,
  imports: [ReactiveFormsModule, CommonModule],
  template: `
    <div class="card bp-card p-4">
      <h2 class="h4 mb-3">Book Consultation</h2>

      @if (store.selectedOfficer(); as officer) {
        <div class="alert alert-info mb-3">
          <strong>Officer:</strong> {{ officer.name }}<br />
          <small>{{ officer.email }} | {{ officer.phone }}</small>
        </div>
      }

      <form [formGroup]="bookingForm" (ngSubmit)="createBooking()" class="mb-4">
        <div class="mb-3">
          <label for="slotStart" class="form-label">Select Time Slot</label>
          <select id="slotStart" class="form-select" formControlName="slotStart">
            <option value="">Choose a time slot</option>
            @for (slot of availableSlots(); track slot) {
              <option [value]="slot">{{ formatSlot(slot) }}</option>
            }
          </select>
          @if (slotStartControl.invalid && slotStartControl.touched) {
            <div class="text-danger small mt-1">Time slot is required</div>
          }
        </div>

        <div class="mb-3">
          <label for="mode" class="form-label">Consultation Mode</label>
          <select id="mode" class="form-select" formControlName="mode">
            <option value="">Select mode</option>
            <option value="VIDEO">Video Consultation</option>
            <option value="BRANCH_VISIT">Branch Visit</option>
          </select>
          @if (modeControl.invalid && modeControl.touched) {
            <div class="text-danger small mt-1">Consultation mode is required</div>
          }
        </div>

        <div class="mb-3">
          <label for="topic" class="form-label">Topic (Optional)</label>
          <input
            type="text"
            id="topic"
            class="form-control"
            formControlName="topic"
            placeholder="e.g., Home loan restructuring"
            maxlength="255"
          />
          <small class="text-muted">Maximum 255 characters</small>
        </div>

        @if (errorMessage()) {
          <div class="alert alert-danger">
            {{ errorMessage() }}
            @if (errorMessage()?.includes('slot')) {
              <button type="button" class="btn btn-sm btn-outline-danger mt-2" (click)="refreshSlots()">
                Refresh Slots
              </button>
            }
          </div>
        }

        <button
          type="submit"
          class="btn btn-primary"
          [disabled]="isLoading() || bookingForm.invalid"
        >
          @if (isLoading()) {
            <span class="spinner-border spinner-border-sm me-2"></span>
          }
          Confirm Booking
        </button>
      </form>

      <div class="mt-4">
        <button type="button" class="btn btn-outline-secondary" (click)="store.back()">
          Back to Officer Selection
        </button>
      </div>
    </div>
  `,
})
export class BookingDetailsStepComponent {
  readonly store = inject(BookingStore);
  private readonly bookingApi = inject(BookingApiService);
  private readonly auth = inject(AuthService);

  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly availableSlots = signal<string[]>([]);

  readonly bookingForm = new FormGroup({
    slotStart: new FormControl('', Validators.required),
    mode: new FormControl<ConsultationMode | ''>('', Validators.required),
    topic: new FormControl('', Validators.maxLength(255)),
  });

  get slotStartControl() {
    return this.bookingForm.controls.slotStart;
  }

  get modeControl() {
    return this.bookingForm.controls.mode;
  }

  constructor() {
    const officer = this.store.selectedOfficer();
    if (officer) {
      this.availableSlots.set(officer.availableSlots);
    }
  }

  createBooking(): void {
    if (this.bookingForm.invalid) {
      this.bookingForm.markAllAsTouched();
      return;
    }

    const session = this.auth.session();
    if (!session?.profileId) {
      this.errorMessage.set('User session not found. Please log in again.');
      return;
    }

    const officer = this.store.selectedOfficer();
    if (!officer) {
      this.errorMessage.set('No officer selected');
      return;
    }

    const { slotStart, mode, topic } = this.bookingForm.value;
    if (!slotStart || !mode) {
      this.errorMessage.set('Please fill in all required fields');
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const request = {
      profileId: session.profileId,
      officerId: officer.officerId,
      mode: mode as ConsultationMode,
      slotStart,
      ...(topic && { topic }),
    };

    this.bookingApi.createBooking(request).subscribe({
      next: (booking) => {
        this.store.booking.set(booking);
        this.isLoading.set(false);
        // Store booking ID for feedback flow (act 11)
        sessionStorage.setItem('bankpilot.lastBookingId', booking.bookingId);
        this.store.next();
      },
      error: (err: HttpErrorResponse) => {
        this.isLoading.set(false);
        if (err.status === 409 && err.error?.code === 'SLOT_UNAVAILABLE') {
          this.errorMessage.set('Selected slot is no longer available. Please choose another slot.');
        } else if (err.status === 400) {
          this.errorMessage.set(err.error?.message || 'Invalid request. Please check your inputs.');
        } else if (err.status === 401) {
          this.errorMessage.set('Unauthorized. Please log in again.');
        } else {
          this.errorMessage.set('Failed to create booking. Please try again.');
        }
      },
    });
  }

  refreshSlots(): void {
    const officer = this.store.selectedOfficer();
    const branch = this.store.selectedBranch();
    const productCategory = this.store.productCategory();

    if (!officer || !branch || !productCategory) {
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.bookingApi.listOfficers({ productCategory, branchId: branch.branchId }).subscribe({
      next: (officers) => {
        const updatedOfficer = officers.find((o) => o.officerId === officer.officerId);
        if (updatedOfficer) {
          this.store.selectedOfficer.set(updatedOfficer);
          this.availableSlots.set(updatedOfficer.availableSlots);
        }
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.errorMessage.set('Failed to refresh slots. Please try again.');
      },
    });
  }

  formatSlot(slot: string): string {
    try {
      const date = new Date(slot);
      return date.toLocaleString('en-US', {
        dateStyle: 'medium',
        timeStyle: 'short',
      });
    } catch {
      return slot;
    }
  }
}

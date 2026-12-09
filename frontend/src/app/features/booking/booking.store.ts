import { Injectable, computed, signal } from '@angular/core';

import { Booking, Branch, Officer, ProductCategory } from '../../core/booking/booking.models';

export type BookingStep = 1 | 2 | 3 | 4;

export const BOOKING_STEPS: readonly { step: BookingStep; label: string; hint: string }[] = [
  { step: 1, label: 'Find Branch', hint: 'Search nearby branches' },
  { step: 2, label: 'Select Officer', hint: 'Choose loan officer' },
  { step: 3, label: 'Book Slot', hint: 'Select time and mode' },
  { step: 4, label: 'Confirmation', hint: 'Booking confirmed' },
];

/** Holds the data passed between the booking steps (branch -> officer -> booking details -> confirmation). */
@Injectable()
export class BookingStore {
  readonly currentStep = signal<BookingStep>(1);
  readonly selectedBranch = signal<Branch | null>(null);
  readonly selectedOfficer = signal<Officer | null>(null);
  readonly productCategory = signal<ProductCategory | null>(null);
  readonly booking = signal<Booking | null>(null);

  /** Steps the customer may open: a step opens once the one before it has produced its result. */
  readonly reachableStep = computed<BookingStep>(() => {
    if (this.booking()) return 4;
    if (this.selectedOfficer()) return 3;
    if (this.selectedBranch()) return 2;
    return 1;
  });

  /** A step is complete once it has produced the data the next step needs. */
  isComplete(step: BookingStep): boolean {
    switch (step) {
      case 1:
        return this.selectedBranch() !== null;
      case 2:
        return this.selectedOfficer() !== null;
      case 3:
        return this.booking() !== null;
      case 4:
        return this.booking() !== null;
    }
  }

  canOpen(step: BookingStep): boolean {
    return step <= this.reachableStep();
  }

  goTo(step: BookingStep): void {
    if (this.canOpen(step)) {
      this.currentStep.set(step);
    }
  }

  next(): void {
    const target = Math.min(this.currentStep() + 1, 4) as BookingStep;
    this.goTo(target);
  }

  back(): void {
    this.currentStep.set(Math.max(this.currentStep() - 1, 1) as BookingStep);
  }

  reset(): void {
    this.currentStep.set(1);
    this.selectedBranch.set(null);
    this.selectedOfficer.set(null);
    this.productCategory.set(null);
    this.booking.set(null);
  }
}

import { Injectable, computed, signal } from '@angular/core';

import {
  ApplicationStatus,
  LoanApplication,
  LoanDocument,
  NeedAnalysis,
  Profile,
} from '../../core/loan/loan.models';

export type JourneyStep = 1 | 2 | 3 | 4 | 5;

export const JOURNEY_STEPS: readonly { step: JourneyStep; label: string; hint: string }[] = [
  { step: 1, label: 'Onboard', hint: 'Your profile' },
  { step: 2, label: 'Guidance', hint: 'Describe your need' },
  { step: 3, label: 'Apply', hint: 'Create application' },
  { step: 4, label: 'Documents', hint: 'Upload documents' },
  { step: 5, label: 'Submit', hint: 'Final submission' },
];

/** What the customer typed on the guidance step; the apply step uses it as defaults. */
export interface NeedInput {
  description: string;
  monthlyIncome?: number;
  requestedAmount?: number;
}

/** Holds the data passed between the journey steps (profileId -> analysis -> application -> documents). */
@Injectable()
export class LoanJourneyStore {
  readonly currentStep = signal<JourneyStep>(1);
  readonly profile = signal<Profile | null>(null);
  readonly needInput = signal<NeedInput | null>(null);
  readonly analysis = signal<NeedAnalysis | null>(null);
  readonly application = signal<LoanApplication | null>(null);
  readonly documents = signal<LoanDocument[]>([]);
  readonly status = signal<ApplicationStatus | null>(null);

  /** Steps the customer may open: a step opens once the one before it has produced its result. */
  readonly reachableStep = computed<JourneyStep>(() => {
    const app = this.application();
    const status = this.status();
    if (app && status && status.pendingItems.length === 0) return 5;
    if (app) return 4;
    if (this.analysis()) return 3;
    if (this.profile()) return 2;
    return 1;
  });

  /** A step is complete once it has produced the data the next step needs. */
  isComplete(step: JourneyStep): boolean {
    switch (step) {
      case 1:
        return this.profile() !== null;
      case 2:
        return this.analysis() !== null;
      case 3:
        return this.application() !== null;
      case 4: {
        const app = this.application();
        const status = this.status();
        return app !== null && status !== null && status.pendingItems.length === 0;
      }
      case 5: {
        const app = this.application();
        return app !== null && app.status === 'SUBMITTED';
      }
    }
  }

  canOpen(step: JourneyStep): boolean {
    return step <= this.reachableStep();
  }

  goTo(step: JourneyStep): void {
    if (this.canOpen(step)) {
      this.currentStep.set(step);
    }
  }

  next(): void {
    const target = Math.min(this.currentStep() + 1, 5) as JourneyStep;
    this.goTo(target);
  }

  back(): void {
    this.currentStep.set(Math.max(this.currentStep() - 1, 1) as JourneyStep);
  }

  reset(): void {
    this.currentStep.set(1);
    this.needInput.set(null);
    this.analysis.set(null);
    this.application.set(null);
    this.documents.set([]);
    this.status.set(null);
  }
}

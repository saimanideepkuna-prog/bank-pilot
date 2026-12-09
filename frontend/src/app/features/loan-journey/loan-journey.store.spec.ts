import { TestBed } from '@angular/core/testing';

import { LoanApplication, NeedAnalysis, Profile } from '../../core/loan/loan.models';
import { LoanJourneyStore } from './loan-journey.store';

const profile: Profile = {
  profileId: 'p1',
  profileType: 'INDIVIDUAL',
  name: 'Priya Sharma',
  email: 'priya@example.com',
  phone: '+919876543210',
  tier: 'STANDARD',
  createdAt: '2026-12-07T10:15:30Z',
};

const analysis: NeedAnalysis = {
  suggestedCategory: 'PERSONAL',
  suggestedProduct: { productId: 'PL-001', name: 'Personal Loan', category: 'PERSONAL' },
  requiredDocuments: ['ID_PROOF'],
  eligibility: 'LIKELY_ELIGIBLE',
  reasons: [],
};

const application: LoanApplication = {
  applicationId: 'a1',
  profileId: 'p1',
  productId: 'PL-001',
  requestedAmount: 800000,
  tenureMonths: 36,
  status: 'DRAFT',
  loanAccountNumber: null,
  requiredDocuments: ['ID_PROOF'],
  createdAt: '2026-12-07T10:20:00Z',
};

describe('LoanJourneyStore', () => {
  let store: LoanJourneyStore;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [LoanJourneyStore] });
    store = TestBed.inject(LoanJourneyStore);
  });

  it('only opens a step once the one before it has produced its result', () => {
    expect(store.canOpen(2)).toBeFalse();

    store.profile.set(profile);
    expect(store.canOpen(2)).toBeTrue();
    expect(store.canOpen(3)).toBeFalse();

    store.analysis.set(analysis);
    expect(store.canOpen(3)).toBeTrue();
    expect(store.canOpen(4)).toBeFalse();

    store.application.set(application);
    expect(store.canOpen(4)).toBeTrue();
  });

  it('ignores a jump to a step that is not reachable yet', () => {
    store.goTo(3);
    expect(store.currentStep()).toBe(1);
  });

  it('completes the documents step only when nothing is pending', () => {
    store.application.set(application);
    store.status.set({
      applicationId: 'a1',
      status: 'DRAFT',
      priority: 'NORMAL',
      documents: [],
      pendingItems: ['Upload ID_PROOF'],
      nextStep: 'Upload the pending document',
      updatedAt: '2026-12-07T11:00:00Z',
    });
    expect(store.isComplete(4)).toBeFalse();

    store.status.update((status) => (status ? { ...status, pendingItems: [] } : status));
    expect(store.isComplete(4)).toBeTrue();
  });

  it('keeps the profile but clears the application when starting over', () => {
    store.profile.set(profile);
    store.analysis.set(analysis);
    store.application.set(application);
    store.goTo(4);

    store.reset();

    expect(store.currentStep()).toBe(1);
    expect(store.profile()).toEqual(profile);
    expect(store.analysis()).toBeNull();
    expect(store.application()).toBeNull();
  });
});

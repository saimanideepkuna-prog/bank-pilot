import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { NeedAnalysis, Profile } from '../../core/loan/loan.models';
import { ApplyStepComponent } from './apply-step.component';
import { LoanJourneyStore } from './loan-journey.store';

const profile: Profile = {
  profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
  profileType: 'INDIVIDUAL',
  name: 'Priya Sharma',
  email: 'priya@example.com',
  phone: '+919876543210',
  tier: 'STANDARD',
  createdAt: '2026-12-07T10:15:30Z',
};

const analysis: NeedAnalysis = {
  suggestedCategory: 'PERSONAL',
  suggestedProduct: {
    productId: 'PL-001',
    name: 'Personal Loan',
    category: 'PERSONAL',
    minAmount: 50000,
    maxAmount: 2000000,
  },
  requiredDocuments: ['ID_PROOF', 'ADDRESS_PROOF'],
  eligibility: 'LIKELY_ELIGIBLE',
  estimatedOffer: { amount: 800000, interestRate: 11.5, tenureMonths: 36, emi: 26376 },
  reasons: [],
};

describe('ApplyStepComponent', () => {
  let fixture: ComponentFixture<ApplyStepComponent>;
  let component: ApplyStepComponent;
  let http: HttpTestingController;
  let store: LoanJourneyStore;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function submit(): void {
    el().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ApplyStepComponent],
      providers: [
        LoanJourneyStore,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    store = TestBed.inject(LoanJourneyStore);
    store.profile.set(profile);
    store.needInput.set({ description: 'Home renovation', monthlyIncome: 85000, requestedAmount: 800000 });
    store.analysis.set(analysis);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ApplyStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('pre-fills the form from the guidance', () => {
    expect(component.form.getRawValue()).toEqual({
      requestedAmount: 800000,
      tenureMonths: 36,
      purpose: 'Home renovation',
    });
  });

  it('creates the application with the contract fields', () => {
    submit();

    const req = http.expectOne('/api/v1/loan-applications');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      profileId: profile.profileId,
      productId: 'PL-001',
      requestedAmount: 800000,
      tenureMonths: 36,
      purpose: 'Home renovation',
    });
    req.flush({
      applicationId: 'a1',
      profileId: profile.profileId,
      productId: 'PL-001',
      requestedAmount: 800000,
      tenureMonths: 36,
      status: 'DRAFT',
      loanAccountNumber: null,
      requiredDocuments: ['ID_PROOF', 'ADDRESS_PROOF'],
      createdAt: '2026-12-07T10:20:00Z',
    });
    fixture.detectChanges();

    expect(store.application()?.status).toBe('DRAFT');
    expect(el().textContent).toContain('is created as');
  });

  it('blocks an amount outside the product range without calling the API', () => {
    component.form.controls.requestedAmount.setValue(10);
    submit();

    http.expectNone('/api/v1/loan-applications');
    expect(el().textContent).toContain('Amount must be at least Rs. 50,000 for this product.');
  });

  it('requires a whole-number tenure of at least one month', () => {
    component.form.controls.tenureMonths.setValue(0);
    submit();
    http.expectNone('/api/v1/loan-applications');

    component.form.controls.tenureMonths.setValue(12.5);
    submit();
    http.expectNone('/api/v1/loan-applications');
    expect(el().textContent).toContain('whole number');
  });

  it('shows the API error message when creation fails', () => {
    submit();
    http
      .expectOne('/api/v1/loan-applications')
      .flush({ code: 'NOT_FOUND', message: 'Product not found' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(store.application()).toBeNull();
    expect(el().textContent).toContain('Product not found');
  });
});

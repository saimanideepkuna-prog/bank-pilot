import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { NeedAnalysis, Profile } from '../../core/loan/loan.models';
import { GuidanceStepComponent } from './guidance-step.component';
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
  suggestedProduct: {
    productId: 'PL-001',
    name: 'Personal Loan',
    category: 'PERSONAL',
    minAmount: 50000,
    maxAmount: 2000000,
  },
  requiredDocuments: ['ID_PROOF', 'ADDRESS_PROOF', 'SALARY_SLIP'],
  eligibility: 'LIKELY_ELIGIBLE',
  estimatedOffer: { amount: 800000, interestRate: 11.5, tenureMonths: 36, emi: 26376 },
  reasons: ['Profile tier is STANDARD, eligible for personal loans', 'Requested amount is within product limits'],
};

describe('GuidanceStepComponent', () => {
  let fixture: ComponentFixture<GuidanceStepComponent>;
  let component: GuidanceStepComponent;
  let http: HttpTestingController;
  let store: LoanJourneyStore;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function submit(): void {
    el().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GuidanceStepComponent],
      providers: [
        LoanJourneyStore,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    store = TestBed.inject(LoanJourneyStore);
    store.profile.set(profile);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GuidanceStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('renders the form with description, income and amount fields', () => {
    expect(el().querySelector('#need-description')).toBeTruthy();
    expect(el().querySelector('#need-income')).toBeTruthy();
    expect(el().querySelector('#need-amount')).toBeTruthy();
    expect(el().querySelector('button[type="submit"]')?.textContent).toContain('Get guidance');
  });

  it('requires description and blocks submit when empty', () => {
    submit();

    expect(el().textContent).toContain('Describe your need to continue.');
    http.expectNone('/api/v1/loan-needs/analyze');
  });

  it('submits valid analysis request with only description', () => {
    component.form.controls.description.setValue('I need a home loan');
    submit();

    const req = http.expectOne('/api/v1/loan-needs/analyze');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      profileId: 'p1',
      description: 'I need a home loan',
    });
    req.flush(analysis);
    fixture.detectChanges();

    expect(store.analysis()).toEqual(analysis);
    expect(component.loading()).toBeFalse();
  });

  it('trims whitespace from description before submitting', () => {
    component.form.controls.description.setValue('  Home renovation  ');
    submit();

    const req = http.expectOne('/api/v1/loan-needs/analyze');
    expect(req.request.body.description).toBe('Home renovation');
    req.flush(analysis);
  });

  it('includes optional income and amount when provided', () => {
    component.form.patchValue({
      description: 'Home renovation',
      monthlyIncome: 85000,
      requestedAmount: 800000,
    });
    submit();

    const req = http.expectOne('/api/v1/loan-needs/analyze');
    expect(req.request.body).toEqual({
      profileId: 'p1',
      description: 'Home renovation',
      monthlyIncome: 85000,
      requestedAmount: 800000,
    });
    req.flush(analysis);
  });

  it('displays the analysis result with product, category, eligibility and offer', () => {
    component.form.controls.description.setValue('Home renovation');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);
    fixture.detectChanges();

    expect(el().textContent).toContain('Personal Loan');
    expect(el().textContent).toContain('Personal loan');
    expect(el().textContent).toContain('Likely eligible');
    expect(el().textContent).toContain('Rs. 8,00,000');
    expect(el().textContent).toContain('11.5% p.a.');
    expect(el().textContent).toContain('36 months');
    expect(el().textContent).toContain('Rs. 26,376');
  });

  it('displays reasons and required documents', () => {
    component.form.controls.description.setValue('Need funds');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);
    fixture.detectChanges();

    expect(el().textContent).toContain('Profile tier is STANDARD');
    expect(el().textContent).toContain('ID proof');
    expect(el().textContent).toContain('Address proof');
    expect(el().textContent).toContain('Salary slip');
  });

  it('shows continue button after analysis which calls store.next', () => {
    component.form.controls.description.setValue('Need funds');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);
    fixture.detectChanges();

    const continueButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Continue to apply')
    ) as HTMLButtonElement;
    expect(continueButton).toBeTruthy();

    spyOn(store, 'next');
    continueButton.click();
    expect(store.next).toHaveBeenCalled();
  });

  it('stores the need input in the store for use by apply step', () => {
    component.form.patchValue({
      description: 'Home renovation',
      monthlyIncome: 85000,
      requestedAmount: 800000,
    });
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);

    expect(store.needInput()).toEqual({
      description: 'Home renovation',
      monthlyIncome: 85000,
      requestedAmount: 800000,
    });
  });

  it('shows loading state during request', () => {
    component.form.controls.description.setValue('Need funds');
    submit();

    expect(component.loading()).toBeTrue();
    expect(el().querySelector('button[type="submit"]')?.textContent).toContain('Analysing');
    expect((el().querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBeTrue();

    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);
    fixture.detectChanges();

    expect(component.loading()).toBeFalse();
  });

  it('blocks non-positive monthly income', () => {
    component.form.patchValue({
      description: 'Need funds',
      monthlyIncome: -1000,
    });
    component.form.controls.monthlyIncome.markAsTouched();
    fixture.detectChanges();

    const errorMessage = component.moneyMessage('monthlyIncome', 'Monthly income');
    expect(errorMessage).toBeTruthy();
    expect(errorMessage).toContain('Monthly income');
  });

  it('blocks non-positive requested amount', () => {
    component.form.patchValue({
      description: 'Need funds',
      requestedAmount: 0,
    });
    component.form.controls.requestedAmount.markAsTouched();
    fixture.detectChanges();

    expect(component.moneyMessage('requestedAmount', 'Requested amount')).toContain('must be greater than zero');
  });

  it('shows API error message on 400 response', () => {
    component.form.controls.description.setValue('x');
    submit();

    http
      .expectOne('/api/v1/loan-needs/analyze')
      .flush(
        { code: 'BAD_REQUEST', message: 'description must be at least 10 characters' },
        { status: 400, statusText: 'Bad Request' }
      );
    fixture.detectChanges();

    expect(component.errorMessage()).toContain('description must be at least 10 characters');
    expect(el().textContent).toContain('description must be at least 10 characters');
    expect(component.loading()).toBeFalse();
  });

  it('shows fallback error message on network failure', () => {
    component.form.controls.description.setValue('Need funds');
    submit();

    http.expectOne('/api/v1/loan-needs/analyze').error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(component.errorMessage()).toContain('could not reach');
    expect(el().textContent).toContain('could not reach');
  });

  it('displays not-eligible result with reasons', () => {
    const notEligible: NeedAnalysis = {
      ...analysis,
      eligibility: 'NOT_ELIGIBLE',
      estimatedOffer: undefined,
      reasons: ['Monthly income below minimum threshold', 'Credit score too low'],
    };

    component.form.controls.description.setValue('Need funds');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(notEligible);
    fixture.detectChanges();

    expect(el().textContent).toContain('Not eligible');
    expect(el().textContent).toContain('Monthly income below minimum threshold');
    expect(el().textContent).toContain('Credit score too low');
    expect(el().querySelector('.text-bg-danger')).toBeTruthy();
  });

  it('displays maybe-eligible with warning badge', () => {
    const maybe: NeedAnalysis = { ...analysis, eligibility: 'MAYBE_ELIGIBLE' };

    component.form.controls.description.setValue('Need funds');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(maybe);
    fixture.detectChanges();

    expect(el().textContent).toContain('May be eligible');
    expect(el().querySelector('.text-bg-warning')).toBeTruthy();
  });

  it('allows editing and resubmitting after getting a result', () => {
    component.form.controls.description.setValue('First need');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(analysis);
    fixture.detectChanges();

    expect(store.analysis()).toEqual(analysis);

    component.form.controls.description.setValue('Different need');
    submit();

    const req = http.expectOne('/api/v1/loan-needs/analyze');
    expect(req.request.body.description).toBe('Different need');
    req.flush({ ...analysis, suggestedCategory: 'HOME' });
    fixture.detectChanges();

    expect(store.analysis()?.suggestedCategory).toBe('HOME');
  });

  it('fills demo values when demo button is clicked', () => {
    const demoButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('example')
    ) as HTMLButtonElement;

    expect(demoButton).toBeTruthy();
    demoButton.click();
    fixture.detectChanges();

    const formValue = component.form.value;
    expect(formValue.description).toContain('home renovation');
    expect(formValue.monthlyIncome).toBe(85000);
    expect(formValue.requestedAmount).toBe(800000);
  });

  it('locks the form when application already exists', () => {
    store.application.set({
      applicationId: 'a1',
      profileId: 'p1',
      productId: 'PL-001',
      requestedAmount: 800000,
      tenureMonths: 36,
      status: 'DRAFT',
      loanAccountNumber: null,
      requiredDocuments: ['ID_PROOF'],
      createdAt: '2026-12-07T10:20:00Z',
    });
    fixture.detectChanges();

    expect(component.locked()).toBeTrue();
    expect(el().textContent).toContain('already started from this guidance');
    expect((el().querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBeTrue();
  });

  it('does not submit when form is invalid', () => {
    component.form.controls.description.setValue('');
    component.form.controls.monthlyIncome.setValue(-100);
    submit();

    http.expectNone('/api/v1/loan-needs/analyze');
    expect(component.form.invalid).toBeTrue();
  });

  it('does not submit when profile is missing', () => {
    store.profile.set(null);
    component.form.controls.description.setValue('Need funds');
    submit();

    http.expectNone('/api/v1/loan-needs/analyze');
    expect(component.form.valid).toBeTrue();
  });

  it('does not submit when locked', () => {
    store.application.set({
      applicationId: 'a1',
      profileId: 'p1',
      productId: 'PL-001',
      requestedAmount: 800000,
      tenureMonths: 36,
      status: 'DRAFT',
      loanAccountNumber: null,
      requiredDocuments: [],
      createdAt: '2026-12-07T10:20:00Z',
    });
    component.form.controls.description.setValue('Need funds');
    submit();

    http.expectNone('/api/v1/loan-needs/analyze');
    expect(component.locked()).toBeTrue();
  });

  it('marks description as invalid when trimmed value is empty', () => {
    component.form.controls.description.setValue('   ');
    submit();

    expect(component.form.controls.description.hasError('required')).toBeTrue();
    http.expectNone('/api/v1/loan-needs/analyze');
  });

  it('restores previously entered need input from store', () => {
    store.needInput.set({ description: 'Previous need', monthlyIncome: 60000, requestedAmount: 500000 });

    const fixture2 = TestBed.createComponent(GuidanceStepComponent);
    fixture2.detectChanges();

    expect(fixture2.componentInstance.form.value.description).toBe('Previous need');
    expect(fixture2.componentInstance.form.value.monthlyIncome).toBe(60000);
    expect(fixture2.componentInstance.form.value.requestedAmount).toBe(500000);
  });

  describe('label methods', () => {
    it('returns correct category labels', () => {
      expect(component.categoryLabel('HOME')).toBe('Home');
      expect(component.categoryLabel('PERSONAL')).toBe('Personal');
      expect(component.categoryLabel('BUSINESS')).toBe('Business');
    });

    it('returns correct document labels', () => {
      expect(component.documentLabel('ID_PROOF')).toBe('ID proof');
      expect(component.documentLabel('SALARY_SLIP')).toBe('Salary slip');
    });

    it('returns correct eligibility labels', () => {
      expect(component.eligibilityLabel('LIKELY_ELIGIBLE')).toBe('Likely eligible');
      expect(component.eligibilityLabel('MAYBE_ELIGIBLE')).toBe('May be eligible');
      expect(component.eligibilityLabel('NOT_ELIGIBLE')).toBe('Not eligible');
    });

    it('returns correct eligibility CSS classes', () => {
      expect(component.eligibilityClass('LIKELY_ELIGIBLE')).toBe('text-bg-success');
      expect(component.eligibilityClass('MAYBE_ELIGIBLE')).toBe('text-bg-warning');
      expect(component.eligibilityClass('NOT_ELIGIBLE')).toBe('text-bg-danger');
    });
  });

  it('handles analysis without estimated offer', () => {
    const noOffer: NeedAnalysis = { ...analysis, estimatedOffer: undefined };

    component.form.controls.description.setValue('Need funds');
    submit();
    http.expectOne('/api/v1/loan-needs/analyze').flush(noOffer);
    fixture.detectChanges();

    expect(el().textContent).not.toContain('Offer amount');
    expect(el().textContent).toContain('Personal Loan');
  });
});

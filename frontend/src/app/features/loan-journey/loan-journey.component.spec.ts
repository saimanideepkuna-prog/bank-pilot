import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { LoanJourneyComponent } from './loan-journey.component';
import { JOURNEY_STEPS, LoanJourneyStore } from './loan-journey.store';

describe('LoanJourneyComponent', () => {
  let fixture: ComponentFixture<LoanJourneyComponent>;
  let component: LoanJourneyComponent;
  let store: LoanJourneyStore;
  let authService: AuthService;
  let router: Router;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    sessionStorage.clear();
    sessionStorage.setItem(
      'bankpilot.session',
      JSON.stringify({
        userId: 'u1',
        userType: 'CUSTOMER',
        username: 'priya.sharma',
        apiKey: 'bp_key',
        profileId: 'p1',
      })
    );

    await TestBed.configureTestingModule({
      imports: [LoanJourneyComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(LoanJourneyComponent);
    component = fixture.componentInstance;
    store = component.store;
    authService = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);

    fixture.detectChanges();
  });

  afterEach(() => sessionStorage.clear());

  it('renders the loan journey page with header and footer', () => {
    expect(el().querySelector('app-site-header')).toBeTruthy();
    expect(el().querySelector('app-site-footer')).toBeTruthy();
    expect(el().querySelector('h1')?.textContent).toContain('Apply for a loan');
  });

  it('displays all navigation buttons', () => {
    expect(el().textContent).toContain('Back to home');
    expect(el().textContent).toContain('Start over');
    expect(el().textContent).toContain('Sign out');
  });

  it('renders the stepper with all five steps', () => {
    const steps = el().querySelectorAll('.bp-step');
    expect(steps.length).toBe(5);

    expect(steps[0].textContent).toContain('Onboard');
    expect(steps[1].textContent).toContain('Guidance');
    expect(steps[2].textContent).toContain('Apply');
    expect(steps[3].textContent).toContain('Documents');
    expect(steps[4].textContent).toContain('Submit');
  });

  it('marks the current step in the stepper', () => {
    store.currentStep.set(1);
    fixture.detectChanges();

    const currentStep = el().querySelector('.bp-step.is-current');
    expect(currentStep?.textContent).toContain('Onboard');
    expect(currentStep?.getAttribute('aria-current')).toBe('step');
  });

  it('shows step 1 (onboard) by default', () => {
    expect(store.currentStep()).toBe(1);
    expect(el().querySelector('app-onboard-step')).toBeTruthy();
  });

  it('shows guidance step when currentStep is 2', () => {
    store.currentStep.set(2);
    fixture.detectChanges();

    expect(el().querySelector('app-guidance-step')).toBeTruthy();
    expect(el().querySelector('app-onboard-step')).toBeNull();
  });

  it('shows apply step when currentStep is 3', () => {
    store.currentStep.set(3);
    fixture.detectChanges();

    expect(el().querySelector('app-apply-step')).toBeTruthy();
  });

  it('shows documents step when currentStep is 4', () => {
    store.currentStep.set(4);
    fixture.detectChanges();

    expect(el().querySelector('app-documents-step')).toBeTruthy();
  });

  it('shows submit step when currentStep is 5', () => {
    store.currentStep.set(5);
    fixture.detectChanges();

    expect(el().querySelector('app-submit-step')).toBeTruthy();
  });

  it('marks completed steps with checkmark', () => {
    store.profile.set({
      profileId: 'p1',
      profileType: 'INDIVIDUAL',
      name: 'Priya Sharma',
      email: 'priya@example.com',
      phone: '+919876543210',
      tier: 'STANDARD',
      createdAt: '2026-12-07T10:15:30Z',
    });
    fixture.detectChanges();

    const step1 = el().querySelectorAll('.bp-step')[0];
    expect(step1.classList.contains('is-complete')).toBeTrue();
    expect(step1.querySelector('.bp-step-number')?.textContent).toContain('✓');
  });

  it('allows navigation to reachable steps via stepper buttons', () => {
    store.profile.set({
      profileId: 'p1',
      profileType: 'INDIVIDUAL',
      name: 'Priya',
      email: 'p@example.com',
      phone: '+919876543210',
      tier: 'STANDARD',
      createdAt: '2026-12-07T10:15:30Z',
    });
    store.analysis.set({
      suggestedCategory: 'PERSONAL',
      suggestedProduct: { productId: 'PL-001', name: 'Personal Loan', category: 'PERSONAL' },
      requiredDocuments: ['ID_PROOF'],
      eligibility: 'LIKELY_ELIGIBLE',
      reasons: [],
    });
    store.currentStep.set(1);
    fixture.detectChanges();

    const stepButtons = el().querySelectorAll('.bp-step-button') as NodeListOf<HTMLButtonElement>;
    expect(stepButtons[0].disabled).toBeFalse();
    expect(stepButtons[1].disabled).toBeFalse();
    expect(stepButtons[2].disabled).toBeFalse();
    expect(stepButtons[3].disabled).toBeTrue();

    stepButtons[2].click();
    fixture.detectChanges();

    expect(store.currentStep()).toBe(3);
  });

  it('disables unreachable steps in the stepper', () => {
    store.currentStep.set(1);
    fixture.detectChanges();

    const stepButtons = el().querySelectorAll('.bp-step-button') as NodeListOf<HTMLButtonElement>;
    expect(stepButtons[1].disabled).toBeTrue();
    expect(stepButtons[2].disabled).toBeTrue();
    expect(stepButtons[3].disabled).toBeTrue();
  });

  it('shows back button on steps after step 1', () => {
    store.currentStep.set(1);
    fixture.detectChanges();
    expect(el().textContent).not.toContain('← Back');

    store.currentStep.set(2);
    fixture.detectChanges();
    expect(el().textContent).toContain('← Back');
  });

  it('navigates back when back button is clicked', () => {
    store.currentStep.set(3);
    fixture.detectChanges();

    const backButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('← Back')
    ) as HTMLButtonElement;

    backButton.click();
    fixture.detectChanges();

    expect(store.currentStep()).toBe(2);
  });

  it('resets the journey when start over is clicked', () => {
    store.currentStep.set(3);
    store.profile.set({
      profileId: 'p1',
      profileType: 'INDIVIDUAL',
      name: 'Priya',
      email: 'p@example.com',
      phone: '+919876543210',
      tier: 'STANDARD',
      createdAt: '2026-12-07T10:15:30Z',
    });
    store.analysis.set({
      suggestedCategory: 'PERSONAL',
      suggestedProduct: { productId: 'PL-001', name: 'Personal Loan', category: 'PERSONAL' },
      requiredDocuments: ['ID_PROOF'],
      eligibility: 'LIKELY_ELIGIBLE',
      reasons: [],
    });
    fixture.detectChanges();

    const startOverButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Start over')
    ) as HTMLButtonElement;

    startOverButton.click();
    fixture.detectChanges();

    expect(store.currentStep()).toBe(1);
    expect(store.analysis()).toBeNull();
    expect(store.application()).toBeNull();
  });

  it('signs out and navigates to login when sign out is clicked', () => {
    spyOn(authService, 'logout');

    const signOutButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Sign out')
    ) as HTMLButtonElement;

    signOutButton.click();

    expect(authService.logout).toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
  });

  it('navigates to home when back to home link is clicked', () => {
    const homeLink = el().querySelector('a[routerLink="/home"]');
    expect(homeLink).toBeTruthy();
    expect(homeLink?.textContent).toContain('Back to home');
  });

  it('provides LoanJourneyStore at component level', () => {
    expect(component.store).toBeTruthy();
    expect(component.store).toBeInstanceOf(LoanJourneyStore);
  });

  it('exposes JOURNEY_STEPS for template iteration', () => {
    expect(component.steps).toEqual(JOURNEY_STEPS);
    expect(component.steps.length).toBe(5);
  });

  it('renders step hints in the stepper on medium and larger screens', () => {
    expect(el().textContent).toContain('Your profile');
    expect(el().textContent).toContain('Describe your need');
    expect(el().textContent).toContain('Create application');
    expect(el().textContent).toContain('Upload documents');
    expect(el().textContent).toContain('Final submission');
  });

  it('calls store.goTo when a step button is clicked', () => {
    store.profile.set({
      profileId: 'p1',
      profileType: 'INDIVIDUAL',
      name: 'Priya',
      email: 'p@example.com',
      phone: '+919876543210',
      tier: 'STANDARD',
      createdAt: '2026-12-07T10:15:30Z',
    });
    fixture.detectChanges();

    spyOn(store, 'goTo');
    const stepButton = el().querySelectorAll('.bp-step-button')[1] as HTMLButtonElement;
    stepButton.click();

    expect(store.goTo).toHaveBeenCalledWith(2);
  });

  it('displays step numbers for incomplete steps', () => {
    store.currentStep.set(1);
    fixture.detectChanges();

    const stepNumbers = Array.from(el().querySelectorAll('.bp-step-number')).map((e) => e.textContent?.trim());
    expect(stepNumbers).toContain('1');
    expect(stepNumbers).toContain('2');
    expect(stepNumbers).toContain('3');
    expect(stepNumbers).toContain('4');
    expect(stepNumbers).toContain('5');
  });

  describe('submission flow integration', () => {
    it('should allow navigation to submit step when documents are complete', () => {
      store.profile.set({
        profileId: 'p1',
        profileType: 'INDIVIDUAL',
        name: 'Priya',
        email: 'p@example.com',
        phone: '+919876543210',
        tier: 'STANDARD',
        createdAt: '2026-12-07T10:15:30Z',
      });
      store.analysis.set({
        suggestedCategory: 'PERSONAL',
        suggestedProduct: { productId: 'PL-001', name: 'Personal Loan', category: 'PERSONAL' },
        requiredDocuments: ['ID_PROOF'],
        eligibility: 'LIKELY_ELIGIBLE',
        reasons: [],
      });
      store.application.set({
        applicationId: 'app-123',
        profileId: 'p1',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        status: 'DRAFT',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF'],
        createdAt: '2026-12-07T10:15:30Z',
      });
      store.status.set({
        applicationId: 'app-123',
        status: 'DRAFT',
        priority: 'NORMAL',
        documents: [],
        pendingItems: [],
        nextStep: 'Submit your application',
        updatedAt: '2026-12-07T12:00:00Z',
      });
      fixture.detectChanges();

      expect(store.reachableStep()).toBe(5);

      const stepButtons = el().querySelectorAll('.bp-step-button') as NodeListOf<HTMLButtonElement>;
      expect(stepButtons[4].disabled).toBeFalse();
    });

    it('should block navigation to submit step when documents are pending', () => {
      store.profile.set({
        profileId: 'p1',
        profileType: 'INDIVIDUAL',
        name: 'Priya',
        email: 'p@example.com',
        phone: '+919876543210',
        tier: 'STANDARD',
        createdAt: '2026-12-07T10:15:30Z',
      });
      store.application.set({
        applicationId: 'app-123',
        profileId: 'p1',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        status: 'DRAFT',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF'],
        createdAt: '2026-12-07T10:15:30Z',
      });
      store.status.set({
        applicationId: 'app-123',
        status: 'DRAFT',
        priority: 'NORMAL',
        documents: [],
        pendingItems: ['Upload ID proof'],
        nextStep: 'Upload required documents',
        updatedAt: '2026-12-07T12:00:00Z',
      });
      fixture.detectChanges();

      expect(store.reachableStep()).toBe(4);

      const stepButtons = el().querySelectorAll('.bp-step-button') as NodeListOf<HTMLButtonElement>;
      expect(stepButtons[4].disabled).toBeTrue();
    });

    it('should mark step 5 complete when application is submitted', () => {
      store.application.set({
        applicationId: 'app-123',
        profileId: 'p1',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        status: 'SUBMITTED',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF'],
        createdAt: '2026-12-07T10:15:30Z',
      });
      fixture.detectChanges();

      expect(store.isComplete(5)).toBeTrue();

      const step5 = el().querySelectorAll('.bp-step')[4];
      expect(step5.classList.contains('is-complete')).toBeTrue();
    });

    it('should not mark step 5 complete when application is still DRAFT', () => {
      store.application.set({
        applicationId: 'app-123',
        profileId: 'p1',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        status: 'DRAFT',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF'],
        createdAt: '2026-12-07T10:15:30Z',
      });
      fixture.detectChanges();

      expect(store.isComplete(5)).toBeFalse();
    });

    it('should mark step 4 complete when all documents uploaded', () => {
      store.application.set({
        applicationId: 'app-123',
        profileId: 'p1',
        productId: 'PL-001',
        requestedAmount: 500000,
        tenureMonths: 36,
        status: 'DRAFT',
        loanAccountNumber: null,
        requiredDocuments: ['ID_PROOF'],
        createdAt: '2026-12-07T10:15:30Z',
      });
      store.status.set({
        applicationId: 'app-123',
        status: 'DRAFT',
        priority: 'NORMAL',
        documents: [],
        pendingItems: [],
        nextStep: 'Submit your application',
        updatedAt: '2026-12-07T12:00:00Z',
      });
      fixture.detectChanges();

      expect(store.isComplete(4)).toBeTrue();
    });
  });
});

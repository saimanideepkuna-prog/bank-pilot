import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { Profile } from '../../core/loan/loan.models';
import { LoanJourneyStore } from './loan-journey.store';
import { OnboardStepComponent } from './onboard-step.component';

const profile: Profile = {
  profileId: 'p1',
  profileType: 'INDIVIDUAL',
  name: 'Priya Sharma',
  email: 'priya@example.com',
  phone: '+919876543210',
  tier: 'STANDARD',
  createdAt: '2026-12-07T10:15:30Z',
};

describe('OnboardStepComponent', () => {
  let fixture: ComponentFixture<OnboardStepComponent>;
  let component: OnboardStepComponent;
  let http: HttpTestingController;
  let store: LoanJourneyStore;
  let authService: AuthService;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function setupTestBed(session: any): void {
    sessionStorage.clear();
    if (session) {
      sessionStorage.setItem('bankpilot.session', JSON.stringify(session));
    }
    TestBed.configureTestingModule({
      imports: [OnboardStepComponent],
      providers: [
        LoanJourneyStore,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    });
    store = TestBed.inject(LoanJourneyStore);
    authService = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  describe('with customer profile', () => {
    beforeEach(() => {
      setupTestBed({
        userId: 'u1',
        userType: 'CUSTOMER',
        username: 'priya.sharma',
        apiKey: 'bp_key',
        profileId: 'p1',
      });
      fixture = TestBed.createComponent(OnboardStepComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('loads the profile on init when profileId exists and profile is not in store', () => {
      const req = http.expectOne('/api/v1/profiles/p1');
      expect(req.request.method).toBe('GET');
      req.flush(profile);
      fixture.detectChanges();

      expect(store.profile()).toEqual(profile);
      expect(component.loading()).toBeFalse();
      expect(component.errorMessage()).toBeNull();
    });

    it('displays all profile fields after successful load', () => {
      http.expectOne('/api/v1/profiles/p1').flush(profile);
      fixture.detectChanges();

      expect(el().textContent).toContain('Priya Sharma');
      expect(el().textContent).toContain('priya@example.com');
      expect(el().textContent).toContain('+919876543210');
      expect(el().textContent).toContain('Individual');
      expect(el().textContent).toContain('Standard');
      expect(el().textContent).toContain('p1');
    });

    it('shows premium badge for premium tier customers', () => {
      http.expectOne('/api/v1/profiles/p1').flush({ ...profile, tier: 'PREMIUM' });
      fixture.detectChanges();

      expect(el().textContent).toContain('Premium');
      expect(el().querySelector('.text-bg-warning')).toBeTruthy();
    });

    it('shows the continue button which navigates to next step', () => {
      http.expectOne('/api/v1/profiles/p1').flush(profile);
      fixture.detectChanges();

      const continueButton = el().querySelector('button') as HTMLButtonElement;
      expect(continueButton.textContent).toContain('Continue to guidance');

      spyOn(store, 'next');
      continueButton.click();
      expect(store.next).toHaveBeenCalled();
    });

    it('shows loading state while fetching profile', () => {
      expect(component.loading()).toBeTrue();
      expect(el().textContent).toContain('Loading your profile');

      http.expectOne('/api/v1/profiles/p1').flush(profile);
    });

    it('does not load profile again if already in store', () => {
      http.expectOne('/api/v1/profiles/p1').flush(profile);
      fixture.detectChanges();

      expect(store.profile()).toEqual(profile);

      // Create a new component instance with profile already in store
      const fixture2 = TestBed.createComponent(OnboardStepComponent);
      const component2 = fixture2.componentInstance;
      fixture2.detectChanges();

      // No HTTP request should be made since profile is already in store
      http.expectNone('/api/v1/profiles/p1');
      expect(component2.loading()).toBeFalse();
      expect(store.profile()).toEqual(profile);
    });

    it('handles 404 error when profile not found', () => {
      http
        .expectOne('/api/v1/profiles/p1')
        .flush({ code: 'NOT_FOUND', message: 'Profile not found' }, { status: 404, statusText: 'Not Found' });
      fixture.detectChanges();

      expect(component.errorMessage()).toContain('Profile not found');
      expect(component.loading()).toBeFalse();
      expect(store.profile()).toBeNull();
      expect(el().textContent).toContain('Profile not found');
    });

    it('handles 401 error with fallback message', () => {
      http
        .expectOne('/api/v1/profiles/p1')
        .flush({ code: 'UNAUTHORIZED', message: 'Invalid API key' }, { status: 401, statusText: 'Unauthorized' });
      fixture.detectChanges();

      // 401 errors use the fallback message since they're not in the 400/404/409 list
      expect(component.errorMessage()).toContain('could not load your profile');
    });

    it('handles network failure with fallback message', () => {
      http.expectOne('/api/v1/profiles/p1').error(new ProgressEvent('error'));
      fixture.detectChanges();

      expect(component.errorMessage()).toContain('could not reach');
      expect(el().textContent).toContain('could not reach');
    });

    it('shows retry button after error and retries when clicked', () => {
      http
        .expectOne('/api/v1/profiles/p1')
        .flush({ code: 'NOT_FOUND', message: 'Profile not found' }, { status: 404, statusText: 'Not Found' });
      fixture.detectChanges();

      const retryButton = el().querySelector('button') as HTMLButtonElement;
      expect(retryButton.textContent).toContain('Try again');

      retryButton.click();
      fixture.detectChanges();

      const retryReq = http.expectOne('/api/v1/profiles/p1');
      retryReq.flush(profile);
      fixture.detectChanges();

      expect(component.errorMessage()).toBeNull();
      expect(store.profile()).toEqual(profile);
    });

    it('clears error message when retrying', () => {
      http.expectOne('/api/v1/profiles/p1').error(new ProgressEvent('error'));
      fixture.detectChanges();

      expect(component.errorMessage()).toBeTruthy();

      component.load();
      expect(component.errorMessage()).toBeNull();
      expect(component.loading()).toBeTrue();

      http.expectOne('/api/v1/profiles/p1').flush(profile);
    });
  });

  describe('without profile (bank employee)', () => {
    beforeEach(() => {
      setupTestBed({
        userId: 'u2',
        userType: 'BANK_EMPLOYEE',
        username: 'officer.smith',
        apiKey: 'bp_emp_key',
        profileId: null,
      });
      fixture = TestBed.createComponent(OnboardStepComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('shows clear message for bank employee without profile', () => {
      expect(el().textContent).toContain('Loan applications are for customers');
      expect(el().textContent).toContain('no customer profile');
      expect(component.profileId).toBeNull();
    });

    it('does not attempt to load profile', () => {
      http.expectNone('/api/v1/profiles/null');
      expect(component.loading()).toBeFalse();
    });

    it('does not call API when load is called without profileId', () => {
      component.load();
      http.expectNone(() => true);
      expect(component.loading()).toBeFalse();
    });
  });

  describe('profileTypeLabel', () => {
    beforeEach(() => {
      setupTestBed({
        userId: 'u1',
        userType: 'CUSTOMER',
        username: 'priya.sharma',
        apiKey: 'bp_key',
        profileId: 'p1',
      });
      fixture = TestBed.createComponent(OnboardStepComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
      http.expectOne('/api/v1/profiles/p1').flush(profile);
    });

    it('returns correct label for INDIVIDUAL', () => {
      expect(component.profileTypeLabel('INDIVIDUAL')).toBe('Individual');
    });

    it('returns correct label for JOINT', () => {
      expect(component.profileTypeLabel('JOINT')).toBe('Joint account holder');
    });

    it('returns correct label for SMALL_BUSINESS', () => {
      expect(component.profileTypeLabel('SMALL_BUSINESS')).toBe('Small business');
    });

    it('returns the type itself for unknown types', () => {
      expect(component.profileTypeLabel('UNKNOWN_TYPE')).toBe('UNKNOWN_TYPE');
    });
  });
});

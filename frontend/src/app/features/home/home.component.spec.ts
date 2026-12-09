import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { HomeComponent } from './home.component';

describe('HomeComponent', () => {
  let fixture: ComponentFixture<HomeComponent>;
  let component: HomeComponent;
  let authService: AuthService;
  let router: Router;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    sessionStorage.clear();

    await TestBed.configureTestingModule({
      imports: [HomeComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);
  });

  afterEach(() => sessionStorage.clear());

  describe('for customer user', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u1',
          userType: 'CUSTOMER',
          username: 'priya.sharma',
          apiKey: 'bp_key',
          profileId: 'p1',
          profileType: 'INDIVIDUAL',
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
    });

    it('renders the home page with header and footer', () => {
      expect(el().querySelector('app-site-header')).toBeTruthy();
      expect(el().querySelector('app-site-footer')).toBeTruthy();
    });

    it('displays welcome message with username', () => {
      expect(el().querySelector('h1')?.textContent).toContain('Welcome, priya.sharma');
    });

    it('shows customer user type', () => {
      expect(el().textContent).toContain('signed in as a customer');
    });

    it('displays profile type when available', () => {
      expect(el().textContent).toContain('Profile type:');
      expect(el().textContent).toContain('Individual');
    });

    it('links to the notifications and status page', () => {
      const notificationsLink = el().querySelector('a[routerLink="/notifications"]');
      expect(notificationsLink).toBeTruthy();
      expect(notificationsLink?.textContent).toContain('Notifications and status');
    });

    it('shows apply for loan button for customers', () => {
      const loanLink = el().querySelector('a[routerLink="/loan"]');
      expect(loanLink).toBeTruthy();
      expect(loanLink?.textContent).toContain('Apply for a loan');
    });

    it('shows sign out button', () => {
      const signOutButton = Array.from(el().querySelectorAll('button')).find((b) =>
        b.textContent?.includes('Sign out')
      );
      expect(signOutButton).toBeTruthy();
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
  });

  describe('for bank employee user', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u2',
          userType: 'BANK_EMPLOYEE',
          username: 'officer.smith',
          apiKey: 'bp_emp_key',
          profileId: null,
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
    });

    it('shows bank employee user type', () => {
      expect(el().textContent).toContain('signed in as a bank employee');
    });

    it('does not show apply for loan button for bank employees', () => {
      const loanLink = el().querySelector('a[routerLink="/loan"]');
      expect(loanLink).toBeNull();
    });

    it('shows sign out button', () => {
      const signOutButton = Array.from(el().querySelectorAll('button')).find((b) =>
        b.textContent?.includes('Sign out')
      );
      expect(signOutButton).toBeTruthy();
    });
  });

  describe('profileTypeLabel', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u1',
          userType: 'CUSTOMER',
          username: 'priya.sharma',
          apiKey: 'bp_key',
          profileId: 'p1',
          profileType: 'INDIVIDUAL',
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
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
  });

  describe('with joint profile type', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u1',
          userType: 'CUSTOMER',
          username: 'joint.user',
          apiKey: 'bp_key',
          profileId: 'p2',
          profileType: 'JOINT',
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
    });

    it('displays joint account holder label', () => {
      expect(el().textContent).toContain('Joint account holder');
    });
  });

  describe('with small business profile type', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u1',
          userType: 'CUSTOMER',
          username: 'business.user',
          apiKey: 'bp_key',
          profileId: 'p3',
          profileType: 'SMALL_BUSINESS',
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
    });

    it('displays small business label', () => {
      expect(el().textContent).toContain('Small business');
    });
  });

  describe('without profile type', () => {
    beforeEach(() => {
      sessionStorage.setItem(
        'bankpilot.session',
        JSON.stringify({
          userId: 'u1',
          userType: 'CUSTOMER',
          username: 'no.profile',
          apiKey: 'bp_key',
          profileId: 'p4',
        })
      );
      fixture = TestBed.createComponent(HomeComponent);
      component = fixture.componentInstance;
      authService = TestBed.inject(AuthService);
      fixture.detectChanges();
    });

    it('does not display profile type section when not available', () => {
      expect(el().textContent).not.toContain('Profile type:');
    });
  });

  it('provides access to auth service session', () => {
    sessionStorage.setItem(
      'bankpilot.session',
      JSON.stringify({
        userId: 'u1',
        userType: 'CUSTOMER',
        username: 'test.user',
        apiKey: 'bp_key',
        profileId: 'p1',
      })
    );
    fixture = TestBed.createComponent(HomeComponent);
    component = fixture.componentInstance;

    expect(component.auth.session()).toBeTruthy();
    expect(component.auth.session()?.username).toBe('test.user');
  });
});

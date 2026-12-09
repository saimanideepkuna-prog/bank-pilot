import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { AppNotification, Profile } from '../../core/profile/profile.models';
import { ProfileService } from '../../core/profile/profile.service';
import { ACHIEVEMENTS, DashboardComponent, LOAN_PRODUCTS, SHOWCASE_ITEMS, timeOfDayGreeting } from './dashboard.component';

describe('DashboardComponent', () => {
  let fixture: ComponentFixture<DashboardComponent>;
  let profiles: jasmine.SpyObj<ProfileService>;

  const profile: Profile = {
    profileId: 'p1',
    profileType: 'INDIVIDUAL',
    name: 'Priya Sharma',
    email: 'priya.sharma@example.com',
    phone: '+919876543210',
    tier: 'STANDARD',
    createdAt: '2026-12-01T10:00:00Z',
  };

  const notes: AppNotification[] = [
    { notificationId: 'n1', profileId: 'p1', type: 'EMI_REMINDER', title: 'EMI due soon', message: 'Your EMI is due on 15 Dec.', applicationId: null, read: false, createdAt: '2026-12-05T09:00:00Z' },
    { notificationId: 'n2', profileId: 'p1', type: 'KYC_RENEWAL', title: 'KYC renewal', message: 'Renew your KYC.', applicationId: null, read: true, createdAt: '2026-12-01T09:00:00Z' },
  ];

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function createWithSession(profileId: string | null, failProfileLoad = false): Promise<void> {
    profiles = jasmine.createSpyObj<ProfileService>('ProfileService', ['getProfile', 'listNotifications', 'markNotificationRead']);
    profiles.getProfile.and.returnValue(failProfileLoad ? throwError(() => new Error('down')) : of(profile));
    profiles.listNotifications.and.returnValue(of(notes));

    TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
        { provide: ProfileService, useValue: profiles },
      ],
    });
    TestBed.inject(AuthService).startSession({
      userId: 'u1',
      userType: profileId ? 'CUSTOMER' : 'BANK_EMPLOYEE',
      username: 'priya.sharma',
      apiKey: 'k',
      profileId,
    });
    await TestBed.compileComponents();
    fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
  }

  describe('for a customer', () => {
    beforeEach(async () => {
      await createWithSession('p1');
    });

    it('loads the profile and notifications for the session profile', () => {
      expect(profiles.getProfile).toHaveBeenCalledWith('p1');
      expect(profiles.listNotifications).toHaveBeenCalledWith('p1');
    });

    it('shows a greeting with the customer name', () => {
      expect(el().textContent).toContain('Priya Sharma');
    });

    it('shows a notifications icon with the unread count', () => {
      const link = el().querySelector('a[aria-label="Notifications"]');
      expect(link?.getAttribute('href')).toBe('/notifications');
      expect(link?.querySelector('.bp-nav-badge')?.textContent?.trim()).toBe('1');
    });

    it('shows an application status icon', () => {
      const link = el().querySelector('a[aria-label="Application status"]');
      expect(link).toBeTruthy();
    });

    it('shows the Loan360 AI heading and the hero call to action', () => {
      expect(el().querySelector('#hero-title')?.textContent).toContain('Loan360 AI');
      const apply = Array.from(el().querySelectorAll('a')).find((a) => a.textContent?.includes('Apply for a loan'));
      expect(apply?.getAttribute('href')).toBe('/loan');
    });

    it('renders each showcase photo once, with alt text', () => {
      const images = el().querySelectorAll<HTMLImageElement>('.bp-flow-card img');
      expect(images.length).toBe(SHOWCASE_ITEMS.length);
      images.forEach((img) => expect(img.getAttribute('alt')).toBeTruthy());
    });

    it('does not move the photo strip on its own', () => {
      const strip = el().querySelector<HTMLElement>('.bp-flow');
      expect(strip).toBeTruthy();
      expect(getComputedStyle(strip!).animationName).toBe('none');
    });

    it('scrolls the photo strip when Previous or Next is pressed', () => {
      const strip = el().querySelector<HTMLElement>('.bp-flow')!;
      spyOn(strip, 'scrollBy');
      const next = el().querySelector<HTMLButtonElement>('button[aria-label="Show next photos"]');
      const previous = el().querySelector<HTMLButtonElement>('button[aria-label="Show previous photos"]');
      next?.click();
      previous?.click();
      expect(strip.scrollBy).toHaveBeenCalledTimes(2);
    });

    it('links the hero "Track my application" button to notifications', () => {
      const track = Array.from(el().querySelectorAll('a')).find((a) => a.textContent?.includes('Track my application'));
      expect(track?.getAttribute('href')).toBe('/notifications');
    });

    it('links the "Book a consultation" button to the booking page', () => {
      const book = Array.from(el().querySelectorAll('a')).find((a) => a.textContent?.includes('Book a consultation'));
      expect(book?.getAttribute('href')).toBe('/booking');
    });

    it('links the bell icon to the notifications page', () => {
      expect(el().querySelector('a[aria-label="Notifications"]')?.getAttribute('href')).toBe('/notifications');
    });

    it('links the application status icon to the loan journey', () => {
      expect(el().querySelector('a[aria-label="Application status"]')?.getAttribute('href')).toBe('/loan');
    });

    it('lists the loan products', () => {
      LOAN_PRODUCTS.forEach((product) => expect(el().textContent).toContain(`${product} loan`));
    });

    it('shows the achievements with the sample-data note', () => {
      ACHIEVEMENTS.forEach((item) => expect(el().textContent).toContain(item.label));
      expect(el().textContent).toContain('Sample figures for demonstration.');
    });

    it('signs out and navigates to login', () => {
      const router = TestBed.inject(Router);
      spyOn(router, 'navigateByUrl').and.resolveTo(true);
      const signOut = Array.from(el().querySelectorAll('button')).find((b) => b.textContent?.includes('Sign out'));
      signOut?.click();
      expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
    });

  });

  describe('when the profile cannot be loaded', () => {
    beforeEach(async () => {
      await createWithSession('p1', true);
    });

    it('shows a load error and still shows the static Loan360 content', () => {
      expect(el().textContent).toContain('We could not load your dashboard');
      expect(el().querySelector('#hero-title')).toBeTruthy();
    });
  });

  describe('for a bank employee', () => {
    beforeEach(async () => {
      await createWithSession(null);
    });

    it('does not show customer icons or the apply call to action', () => {
      expect(el().querySelector('a[aria-label="Notifications"]')).toBeNull();
      expect(el().querySelector('a[href="/loan"]')).toBeNull();
    });

    it('does not call the customer APIs', () => {
      expect(profiles.getProfile).not.toHaveBeenCalled();
      expect(profiles.listNotifications).not.toHaveBeenCalled();
    });
  });

  describe('timeOfDayGreeting', () => {
    it('returns morning before noon', () => {
      expect(timeOfDayGreeting(new Date(2026, 0, 1, 9))).toBe('Good morning');
    });

    it('returns afternoon from noon until 5 pm', () => {
      expect(timeOfDayGreeting(new Date(2026, 0, 1, 14))).toBe('Good afternoon');
    });

    it('returns evening from 5 pm', () => {
      expect(timeOfDayGreeting(new Date(2026, 0, 1, 19))).toBe('Good evening');
    });
  });
});

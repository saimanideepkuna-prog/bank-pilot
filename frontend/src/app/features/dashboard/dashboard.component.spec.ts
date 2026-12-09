import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { AppNotification, LinkedProduct, Profile } from '../../core/profile/profile.models';
import { ProfileService } from '../../core/profile/profile.service';
import { DashboardComponent, timeOfDayGreeting } from './dashboard.component';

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

  const products: LinkedProduct[] = [
    { linkId: 'l1', profileId: 'p1', productType: 'ACCOUNT', productNumber: '123456789012', applicationId: null, status: 'ACTIVE', balance: 25000, currency: 'INR' },
    { linkId: 'l2', profileId: 'p1', productType: 'LOAN', productNumber: '998877665544', applicationId: 'a1', status: 'ACTIVE', balance: 180000, currency: 'INR' },
  ];

  const notes: AppNotification[] = [
    { notificationId: 'n1', profileId: 'p1', type: 'EMI_REMINDER', title: 'EMI due soon', message: 'Your EMI is due on 15 Dec.', applicationId: null, read: false, createdAt: '2026-12-05T09:00:00Z' },
    { notificationId: 'n2', profileId: 'p1', type: 'KYC_RENEWAL', title: 'KYC renewal', message: 'Renew your KYC.', applicationId: null, read: true, createdAt: '2026-12-01T09:00:00Z' },
  ];

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function createWithSession(profileId: string | null): Promise<void> {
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

  beforeEach(() => {
    sessionStorage.clear();
    profiles = jasmine.createSpyObj<ProfileService>('ProfileService', [
      'getProfile',
      'listLinkedProducts',
      'listNotifications',
      'markNotificationRead',
    ]);
    profiles.getProfile.and.returnValue(of(profile));
    profiles.listLinkedProducts.and.returnValue(of(products));
    profiles.listNotifications.and.returnValue(of(notes));
  });

  afterEach(() => sessionStorage.clear());

  it('shows the greeting, profile type and tier from the profile', async () => {
    await createWithSession('p1');

    expect(el().textContent).toContain('Priya Sharma');
    expect(el().textContent).toContain('Individual');
    expect(el().textContent).toContain('Standard customer');
  });

  it('lists accounts and loans with the last four digits only', async () => {
    await createWithSession('p1');

    expect(el().textContent).toContain('Account ending 9012');
    expect(el().textContent).toContain('Loan ending 5544');
    expect(el().textContent).not.toContain('123456789012');
    expect(el().textContent).toContain('Outstanding');
  });

  it('shows recent notifications and the unread count', async () => {
    await createWithSession('p1');

    expect(el().textContent).toContain('EMI due soon');
    expect(el().textContent).toContain('1 unread');
  });

  it('marks a notification as read and updates the unread count', async () => {
    profiles.markNotificationRead.and.returnValue(of({ ...notes[0], read: true }));
    await createWithSession('p1');

    const button = Array.from(el().querySelectorAll('button')).find((b) => b.textContent?.includes('Mark read')) as HTMLButtonElement;
    button.click();
    fixture.detectChanges();

    expect(profiles.markNotificationRead).toHaveBeenCalledWith('n1');
    expect(el().textContent).not.toContain('unread');
  });

  it('locks premium services for standard customers', async () => {
    await createWithSession('p1');

    expect(el().textContent).toContain('Available to Premium customers');
  });

  it('shows premium customer status for premium customers', async () => {
    profiles.getProfile.and.returnValue(of({ ...profile, tier: 'PREMIUM' }));
    await createWithSession('p1');

    expect(el().textContent).toContain('Premium customer');
    expect(el().textContent).not.toContain('Available to Premium customers');
  });

  it('shows an error message when the dashboard cannot be loaded', async () => {
    profiles.getProfile.and.returnValue(throwError(() => new Error('down')));
    await createWithSession('p1');

    expect(el().querySelector('[role="alert"]')?.textContent).toContain('We could not load your dashboard');
  });

  it('shows the staff message and makes no API calls for bank employees', async () => {
    await createWithSession(null);

    expect(el().textContent).toContain('Bank employee dashboard');
    expect(profiles.getProfile).not.toHaveBeenCalled();
  });

  it('chooses the greeting by time of day', () => {
    expect(timeOfDayGreeting(new Date(2026, 11, 8, 9))).toBe('Good morning');
    expect(timeOfDayGreeting(new Date(2026, 11, 8, 14))).toBe('Good afternoon');
    expect(timeOfDayGreeting(new Date(2026, 11, 8, 20))).toBe('Good evening');
  });
});

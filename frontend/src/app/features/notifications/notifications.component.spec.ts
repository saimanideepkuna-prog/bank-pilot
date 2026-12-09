import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { Notification } from '../../core/loan/loan.models';
import { NotificationsComponent } from './notifications.component';

const mockNotifications: Notification[] = [
  {
    notificationId: 'n1',
    profileId: 'p1',
    type: 'DOCUMENT_REQUEST',
    title: 'Document required',
    message: 'Please upload your address proof to continue your loan application.',
    applicationId: 'a1',
    read: false,
    createdAt: '2026-12-07T11:05:00Z',
  },
  {
    notificationId: 'n2',
    profileId: 'p1',
    type: 'STATUS_UPDATE',
    title: 'Application submitted',
    message: 'Your loan application has been submitted successfully.',
    applicationId: 'a1',
    read: true,
    createdAt: '2026-12-06T10:00:00Z',
  },
  {
    notificationId: 'n3',
    profileId: 'p1',
    type: 'EMI_REMINDER',
    title: 'EMI payment due',
    message: 'Your EMI payment of Rs. 26,376 is due on 15th December.',
    applicationId: null,
    read: false,
    createdAt: '2026-12-05T09:00:00Z',
  },
];

describe('NotificationsComponent', () => {
  let fixture: ComponentFixture<NotificationsComponent>;
  let component: NotificationsComponent;
  let http: HttpTestingController;
  let router: Router;
  let authService: AuthService;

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
      imports: [NotificationsComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(NotificationsComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    authService = TestBed.inject(AuthService);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('renders the notifications page with header and footer', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(el().querySelector('app-site-header')).toBeTruthy();
    expect(el().querySelector('app-site-footer')).toBeTruthy();
    expect(el().querySelector('h1')?.textContent).toContain('Notifications');
  });

  it('loads notifications on init', () => {
    fixture.detectChanges();

    const req = http.expectOne('/api/v1/profiles/p1/notifications');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('unreadOnly')).toBeNull();

    req.flush(mockNotifications);
    fixture.detectChanges();

    expect(component.notifications()).toEqual(mockNotifications);
    expect(component.loading()).toBeFalse();
  });

  it('displays loading state while fetching notifications', () => {
    fixture.detectChanges();

    expect(component.loading()).toBeTrue();
    expect(el().textContent).toContain('Loading your notifications');

    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
  });

  it('displays all notifications by default', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(component.filteredNotifications().length).toBe(3);
    expect(el().textContent).toContain('Document required');
    expect(el().textContent).toContain('Application submitted');
    expect(el().textContent).toContain('EMI payment due');
  });

  it('shows unread count', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(component.unreadCount()).toBe(2);
    expect(el().textContent).toContain('Unread (2)');
  });

  it('filters to show only unread notifications', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const unreadButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Unread')
    ) as HTMLButtonElement;

    unreadButton.click();
    fixture.detectChanges();

    expect(component.showUnreadOnly()).toBeTrue();
    expect(component.filteredNotifications().length).toBe(2);
    expect(el().textContent).toContain('Document required');
    expect(el().textContent).not.toContain('Application submitted');
  });

  it('switches back to show all notifications', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    component.showUnread();
    fixture.detectChanges();
    expect(component.filteredNotifications().length).toBe(2);

    const allButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('All')
    ) as HTMLButtonElement;

    allButton.click();
    fixture.detectChanges();

    expect(component.showUnreadOnly()).toBeFalse();
    expect(component.filteredNotifications().length).toBe(3);
  });

  it('marks a notification as read when clicked', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const notificationItem = el().querySelectorAll('.list-group-item')[0] as HTMLElement;
    notificationItem.click();
    fixture.detectChanges();

    const req = http.expectOne('/api/v1/notifications/n1/read');
    expect(req.request.method).toBe('PUT');

    const updated = { ...mockNotifications[0], read: true };
    req.flush(updated);
    fixture.detectChanges();

    expect(component.notifications()[0].read).toBeTrue();
    expect(component.unreadCount()).toBe(1);
  });

  it('marks a notification as read via button', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const markReadButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Mark as read')
    ) as HTMLButtonElement;

    markReadButton.click();
    fixture.detectChanges();

    const req = http.expectOne('/api/v1/notifications/n1/read');
    const updated = { ...mockNotifications[0], read: true };
    req.flush(updated);
    fixture.detectChanges();

    expect(component.unreadCount()).toBe(1);
  });

  it('marks all notifications as read', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const markAllButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Mark all as read')
    ) as HTMLButtonElement;

    markAllButton.click();
    fixture.detectChanges();

    // Expect 2 requests for 2 unread notifications
    const req1 = http.expectOne('/api/v1/notifications/n1/read');
    const req2 = http.expectOne('/api/v1/notifications/n3/read');

    req1.flush({ ...mockNotifications[0], read: true });
    req2.flush({ ...mockNotifications[2], read: true });
    fixture.detectChanges();

    expect(component.unreadCount()).toBe(0);
  });

  it('displays notification type icons', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(component.getNotificationIcon('DOCUMENT_REQUEST')).toBe('📄');
    expect(component.getNotificationIcon('STATUS_UPDATE')).toBe('📢');
    expect(component.getNotificationIcon('EMI_REMINDER')).toBe('💰');
  });

  it('displays notification type labels', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(component.getNotificationTypeLabel('DOCUMENT_REQUEST')).toBe('Document Request');
    expect(component.getNotificationTypeLabel('STATUS_UPDATE')).toBe('Status Update');
    expect(component.getNotificationTypeLabel('EMI_REMINDER')).toBe('EMI Reminder');
  });

  it('shows new badge for unread notifications', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const badges = Array.from(el().querySelectorAll('.badge.bg-primary'));
    expect(badges.length).toBe(2); // 2 unread notifications
    expect(badges[0].textContent).toContain('New');
  });

  it('displays empty state when no notifications', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush([]);
    fixture.detectChanges();

    expect(el().textContent).toContain('No notifications');
    expect(el().textContent).toContain("You don't have any notifications yet");
  });

  it('displays empty state for unread when all are read', () => {
    const allRead = mockNotifications.map((n) => ({ ...n, read: true }));
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(allRead);
    fixture.detectChanges();

    component.showUnread();
    fixture.detectChanges();

    expect(el().textContent).toContain('No notifications');
    expect(el().textContent).toContain("You're all caught up");
  });

  it('shows application link for notifications with applicationId', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    expect(el().textContent).toContain('View Application');
  });

  it('formats date as relative time', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    // Test that formatDate returns a non-empty string
    expect(component.formatDate('2026-12-07T11:05:00Z')).toBeTruthy();
    expect(component.formatDate('2026-12-07T11:05:00Z').length).toBeGreaterThan(0);

    // Test specific mock notification dates are formatted
    const formattedDate1 = component.formatDate(mockNotifications[0].createdAt);
    const formattedDate2 = component.formatDate(mockNotifications[1].createdAt);
    expect(formattedDate1).toBeTruthy();
    expect(formattedDate2).toBeTruthy();
  });

  it('handles error when loading notifications', () => {
    fixture.detectChanges();

    http
      .expectOne('/api/v1/profiles/p1/notifications')
      .flush({ code: 'NOT_FOUND', message: 'Profile not found' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(component.errorMessage()).toContain('Profile not found');
    expect(component.loading()).toBeFalse();
    expect(el().textContent).toContain('Could not load notifications');
  });

  it('handles network failure when loading notifications', () => {
    fixture.detectChanges();

    http.expectOne('/api/v1/profiles/p1/notifications').error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(component.errorMessage()).toContain('Could not reach the server');
  });

  it('shows retry button after error', () => {
    fixture.detectChanges();
    http
      .expectOne('/api/v1/profiles/p1/notifications')
      .flush({ code: 'ERROR', message: 'Server error' }, { status: 500, statusText: 'Internal Server Error' });
    fixture.detectChanges();

    const retryButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Try again')
    ) as HTMLButtonElement;

    expect(retryButton).toBeTruthy();

    retryButton.click();
    fixture.detectChanges();

    const retryReq = http.expectOne('/api/v1/profiles/p1/notifications');
    retryReq.flush(mockNotifications);
    fixture.detectChanges();

    expect(component.errorMessage()).toBeNull();
    expect(component.notifications().length).toBe(3);
  });

  it('shows error when no profile found', () => {
    sessionStorage.clear();
    const fixture2 = TestBed.createComponent(NotificationsComponent);
    fixture2.detectChanges();

    expect(fixture2.componentInstance.errorMessage()).toContain('No profile found');
  });

  it('signs out and navigates to login', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    spyOn(authService, 'logout');

    const signOutButton = Array.from(el().querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Sign out')
    ) as HTMLButtonElement;

    signOutButton.click();

    expect(authService.logout).toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login');
  });

  it('navigates back to home', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const homeLink = el().querySelector('a[routerLink="/home"]');
    expect(homeLink).toBeTruthy();
    expect(homeLink?.textContent).toContain('Back to home');
  });

  it('does not mark already read notification as read again', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const readNotification = component.notifications()[1]; // Already read (n2)
    expect(readNotification.read).toBeTrue();

    // Call markAsRead on already-read notification
    component.markAsRead(readNotification);

    // No additional expectations - the afterEach will verify no unexpected requests
  });

  it('stops event propagation when marking as read via button', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    const event = new MouseEvent('click');
    spyOn(event, 'stopPropagation');

    component.markAsRead(mockNotifications[0], event);
    fixture.detectChanges();

    expect(event.stopPropagation).toHaveBeenCalled();

    const req = http.expectOne('/api/v1/notifications/n1/read');
    req.flush({ ...mockNotifications[0], read: true });
  });

  it('handles error silently when marking notification as read fails', () => {
    fixture.detectChanges();
    http.expectOne('/api/v1/profiles/p1/notifications').flush(mockNotifications);
    fixture.detectChanges();

    spyOn(console, 'error');

    component.markAsRead(mockNotifications[0]);

    http
      .expectOne('/api/v1/notifications/n1/read')
      .flush({ code: 'ERROR', message: 'Failed' }, { status: 500, statusText: 'Internal Server Error' });

    expect(console.error).toHaveBeenCalled();
    // Should not break the UI
    expect(component.notifications().length).toBe(3);
  });
});

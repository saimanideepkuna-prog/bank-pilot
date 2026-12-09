import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';

import { ProfileType } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { AppNotification, LinkedProduct, Profile } from '../../core/profile/profile.models';
import { ProfileService } from '../../core/profile/profile.service';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';

const PROFILE_TYPE_LABELS: Record<ProfileType, string> = {
  INDIVIDUAL: 'Individual',
  JOINT: 'Joint account holder',
  SMALL_BUSINESS: 'Small business',
};

/** Customer dashboard: greeting, profile and tier, and the service cards from the requirements. */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [DatePipe, SiteHeaderComponent, SiteFooterComponent],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly profiles = inject(ProfileService);
  private readonly router = inject(Router);

  readonly session = this.auth.session;
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  readonly profile = signal<Profile | null>(null);
  readonly products = signal<LinkedProduct[]>([]);
  readonly notifications = signal<AppNotification[]>([]);
  readonly markingRead = signal<string | null>(null);

  readonly greeting = computed(() => {
    const name = this.profile()?.name ?? this.session()?.username ?? '';
    return `${timeOfDayGreeting(new Date())}, ${name}`;
  });

  readonly accounts = computed(() => this.products().filter((p) => p.productType === 'ACCOUNT' && p.status === 'ACTIVE'));
  readonly loans = computed(() => this.products().filter((p) => p.productType === 'LOAN' && p.status === 'ACTIVE'));
  readonly unreadCount = computed(() => this.notifications().filter((n) => !n.read).length);
  /** Newest first, first three only, for the notifications card. */
  readonly recentNotifications = computed(() =>
    [...this.notifications()]
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .slice(0, 3),
  );

  ngOnInit(): void {
    const profileId = this.session()?.profileId;
    if (!profileId) {
      // Bank employees have no customer profile.
      this.loading.set(false);
      return;
    }

    forkJoin({
      profile: this.profiles.getProfile(profileId),
      products: this.profiles.listLinkedProducts(profileId),
      notifications: this.profiles.listNotifications(profileId),
    }).subscribe({
      next: ({ profile, products, notifications }) => {
        this.profile.set(profile);
        this.products.set(products);
        this.notifications.set(notifications);
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set('We could not load your dashboard. Please try again shortly.');
        this.loading.set(false);
      },
    });
  }

  profileTypeLabel(type: ProfileType): string {
    return PROFILE_TYPE_LABELS[type];
  }

  formatMoney(amount: number, currency: string): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
  }

  markRead(notification: AppNotification): void {
    if (notification.read || this.markingRead()) {
      return;
    }
    this.markingRead.set(notification.notificationId);
    this.profiles.markNotificationRead(notification.notificationId).subscribe({
      next: (updated) => {
        this.notifications.update((list) =>
          list.map((n) => (n.notificationId === updated.notificationId ? { ...n, read: true } : n)),
        );
        this.markingRead.set(null);
      },
      error: () => this.markingRead.set(null),
    });
  }

  logout(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}

/** Morning, afternoon or evening, based on the local hour. */
export function timeOfDayGreeting(now: Date): string {
  const hour = now.getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}

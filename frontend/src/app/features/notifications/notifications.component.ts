import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../core/auth/auth.service';
import { LoanApiService } from '../../core/loan/loan-api.service';
import { Notification, NOTIFICATION_TYPE_LABELS, NOTIFICATION_TYPE_ICONS } from '../../core/loan/loan.models';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';

/** Act 5: Nudge - Customer views notifications and reminders. */
@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [RouterLink, SiteHeaderComponent, SiteFooterComponent],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="d-flex justify-content-between align-items-center mb-4">
          <h1 class="h3 fw-bold mb-0">Notifications</h1>
          <div class="d-flex gap-2">
            <a routerLink="/home" class="btn btn-outline-secondary btn-sm">Back to home</a>
            <button type="button" class="btn btn-outline-primary btn-sm" (click)="signOut()">Sign out</button>
          </div>
        </div>

        @if (loading()) {
          <div class="text-center py-5">
            <div class="spinner-border text-primary" role="status">
              <span class="visually-hidden">Loading notifications...</span>
            </div>
            <p class="mt-3 text-secondary">Loading your notifications...</p>
          </div>
        } @else if (errorMessage()) {
          <div class="alert alert-danger" role="alert">
            <h5 class="alert-heading">Could not load notifications</h5>
            <p class="mb-0">{{ errorMessage() }}</p>
            <hr />
            <button type="button" class="btn btn-sm btn-outline-danger" (click)="loadNotifications()">
              Try again
            </button>
          </div>
        } @else {
          <div class="row mb-3">
            <div class="col-md-6">
              <div class="btn-group" role="group">
                <button
                  type="button"
                  class="btn"
                  [class.btn-primary]="!showUnreadOnly()"
                  [class.btn-outline-primary]="showUnreadOnly()"
                  (click)="showAll()"
                >
                  All ({{ notifications().length }})
                </button>
                <button
                  type="button"
                  class="btn"
                  [class.btn-primary]="showUnreadOnly()"
                  [class.btn-outline-primary]="!showUnreadOnly()"
                  (click)="showUnread()"
                >
                  Unread ({{ unreadCount() }})
                </button>
              </div>
            </div>
            @if (notifications().length > 0) {
              <div class="col-md-6 text-md-end">
                <button type="button" class="btn btn-sm btn-outline-secondary" (click)="markAllAsRead()">
                  Mark all as read
                </button>
              </div>
            }
          </div>

          @if (filteredNotifications().length === 0) {
            <div class="card bp-card p-5 text-center">
              <div class="mb-3">
                <svg width="64" height="64" fill="currentColor" class="text-secondary">
                  <use href="#icon-bell" />
                </svg>
              </div>
              <h5 class="text-secondary">No notifications</h5>
              <p class="text-muted mb-0">
                @if (showUnreadOnly()) {
                  You're all caught up! No unread notifications.
                } @else {
                  You don't have any notifications yet.
                }
              </p>
            </div>
          } @else {
            <div class="list-group">
              @for (notification of filteredNotifications(); track notification.notificationId) {
                <div
                  class="list-group-item list-group-item-action"
                  [class.list-group-item-light]="notification.read"
                  [class.border-start]="!notification.read"
                  [class.border-primary]="!notification.read"
                  [class.border-4]="!notification.read"
                  role="button"
                  (click)="handleNotificationClick(notification)"
                >
                  <div class="d-flex w-100 justify-content-between align-items-start">
                    <div class="flex-grow-1">
                      <div class="d-flex align-items-center gap-2 mb-1">
                        <span class="fs-4">{{ getNotificationIcon(notification.type) }}</span>
                        <h6 class="mb-0" [class.fw-bold]="!notification.read">{{ notification.title }}</h6>
                        @if (!notification.read) {
                          <span class="badge bg-primary">New</span>
                        }
                      </div>
                      <p class="mb-1" [class.text-muted]="notification.read">{{ notification.message }}</p>
                      <div class="d-flex gap-3">
                        <small class="text-muted">
                          <span class="badge bg-secondary">{{ getNotificationTypeLabel(notification.type) }}</span>
                        </small>
                        <small class="text-muted">{{ formatDate(notification.createdAt) }}</small>
                        @if (notification.applicationId) {
                          <small class="text-muted">
                            <a
                              [routerLink]="['/loan']"
                              class="text-decoration-none"
                              (click)="$event.stopPropagation()"
                            >
                              View Application →
                            </a>
                          </small>
                        }
                      </div>
                    </div>
                    <div>
                      @if (!notification.read) {
                        <button
                          type="button"
                          class="btn btn-sm btn-outline-primary"
                          (click)="markAsRead(notification, $event)"
                        >
                          Mark as read
                        </button>
                      }
                    </div>
                  </div>
                </div>
              }
            </div>
          }
        }
      </div>
    </main>

    <app-site-footer />

    <svg style="display: none;">
      <symbol id="icon-bell" viewBox="0 0 16 16">
        <path d="M8 16a2 2 0 0 0 2-2H6a2 2 0 0 0 2 2zM8 1.918l-.797.161A4.002 4.002 0 0 0 4 6c0 .628-.134 2.197-.459 3.742-.16.767-.376 1.566-.663 2.258h10.244c-.287-.692-.502-1.49-.663-2.258C12.134 8.197 12 6.628 12 6a4.002 4.002 0 0 0-3.203-3.92L8 1.917zM14.22 12c.223.447.481.801.78 1H1c.299-.199.557-.553.78-1C2.68 10.2 3 6.88 3 6c0-2.42 1.72-4.44 4.005-4.901a1 1 0 1 1 1.99 0A5.002 5.002 0 0 1 13 6c0 .88.32 4.2 1.22 6z"/>
      </symbol>
    </svg>
  `,
})
export class NotificationsComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly api = inject(LoanApiService);
  private readonly router = inject(Router);

  readonly notifications = signal<Notification[]>([]);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly showUnreadOnly = signal(false);

  readonly filteredNotifications = signal<Notification[]>([]);
  readonly unreadCount = signal(0);

  ngOnInit(): void {
    this.loadNotifications();
  }

  loadNotifications(): void {
    const profileId = this.auth.session()?.profileId;
    if (!profileId) {
      this.errorMessage.set('No profile found. Please sign in again.');
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    this.api.getNotifications(profileId, false).subscribe({
      next: (data) => {
        this.notifications.set(data);
        this.updateFilteredNotifications();
        this.updateUnreadCount();
        this.loading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.loading.set(false);
        if (err.status === 0) {
          this.errorMessage.set('Could not reach the server. Please check your connection and try again.');
        } else if (err.error?.message) {
          this.errorMessage.set(err.error.message);
        } else {
          this.errorMessage.set('Failed to load notifications. Please try again.');
        }
      },
    });
  }

  showAll(): void {
    this.showUnreadOnly.set(false);
    this.updateFilteredNotifications();
  }

  showUnread(): void {
    this.showUnreadOnly.set(true);
    this.updateFilteredNotifications();
  }

  private updateFilteredNotifications(): void {
    if (this.showUnreadOnly()) {
      this.filteredNotifications.set(this.notifications().filter((n) => !n.read));
    } else {
      this.filteredNotifications.set(this.notifications());
    }
  }

  private updateUnreadCount(): void {
    this.unreadCount.set(this.notifications().filter((n) => !n.read).length);
  }

  handleNotificationClick(notification: Notification): void {
    if (!notification.read) {
      this.markAsRead(notification);
    }
  }

  markAsRead(notification: Notification, event?: Event): void {
    if (event) {
      event.stopPropagation();
    }

    if (notification.read) {
      return;
    }

    this.api.markNotificationRead(notification.notificationId).subscribe({
      next: (updated) => {
        const current = this.notifications();
        const index = current.findIndex((n) => n.notificationId === notification.notificationId);
        if (index !== -1) {
          const updatedList = [...current];
          updatedList[index] = updated;
          this.notifications.set(updatedList);
          this.updateFilteredNotifications();
          this.updateUnreadCount();
        }
      },
      error: (err: HttpErrorResponse) => {
        console.error('Failed to mark notification as read:', err);
      },
    });
  }

  markAllAsRead(): void {
    const unread = this.notifications().filter((n) => !n.read);
    unread.forEach((notification) => {
      this.api.markNotificationRead(notification.notificationId).subscribe({
        next: (updated) => {
          const current = this.notifications();
          const index = current.findIndex((n) => n.notificationId === notification.notificationId);
          if (index !== -1) {
            const updatedList = [...current];
            updatedList[index] = updated;
            this.notifications.set(updatedList);
            this.updateFilteredNotifications();
            this.updateUnreadCount();
          }
        },
      });
    });
  }

  getNotificationIcon(type: string): string {
    return NOTIFICATION_TYPE_ICONS[type as keyof typeof NOTIFICATION_TYPE_ICONS] || '📢';
  }

  getNotificationTypeLabel(type: string): string {
    return NOTIFICATION_TYPE_LABELS[type as keyof typeof NOTIFICATION_TYPE_LABELS] || type;
  }

  formatDate(dateString: string): string {
    const date = new Date(dateString);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMs / 3600000);
    const diffDays = Math.floor(diffMs / 86400000);

    if (diffMins < 1) return 'Just now';
    if (diffMins < 60) return `${diffMins} minute${diffMins > 1 ? 's' : ''} ago`;
    if (diffHours < 24) return `${diffHours} hour${diffHours > 1 ? 's' : ''} ago`;
    if (diffDays < 7) return `${diffDays} day${diffDays > 1 ? 's' : ''} ago`;

    return date.toLocaleDateString('en-IN', { year: 'numeric', month: 'short', day: 'numeric' });
  }

  signOut(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}

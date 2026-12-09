import { DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { EMPTY, Subject, catchError, filter, interval, merge, of, switchMap } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { ApplicationStatus, DOCUMENT_LABELS, VALIDATION_LABELS } from '../../core/loan/loan.models';
import { LoanApiService } from '../../core/loan/loan-api.service';
import {
  APPLICATION_STATUS_LABELS,
  AppNotification,
  ApplicationPriorityValue,
  NOTIFICATION_POLL_INTERVAL_MS,
  NOTIFICATION_TYPE_LABELS,
  NOTIFICATION_TYPES,
  NotificationType,
  PriorityResult,
  SetPriorityRequest,
} from '../../core/notification/notification.models';
import { NotificationApiService } from '../../core/notification/notification-api.service';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';
import { apiErrorMessage } from '../loan-journey/api-error-message';

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Local calendar date as YYYY-MM-DD, so it compares correctly with the date input value. */
function todayIso(): string {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

function notPastDate(control: AbstractControl): ValidationErrors | null {
  const value = control.value as string;
  return value && value < todayIso() ? { pastDate: true } : null;
}

/**
 * Notifications and status tracking (docs/api/03-notification-status-api.yaml, Confluence section 3).
 * Lists policy notifications, tracks an application's status and document validation, and lets a customer
 * flag an application as urgent with a reason and deadline. Lists and status refresh every few seconds.
 */
@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, RouterLink, SiteHeaderComponent, SiteFooterComponent],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h1 class="h3 fw-bold mb-0">Notifications and status</h1>
          <a routerLink="/home" class="btn btn-outline-secondary btn-sm">Back to home</a>
        </div>

        @if (!profileId()) {
          <section class="card bp-card p-4">
            <p class="mb-0">Notifications are available to customer accounts.</p>
          </section>
        } @else {
          <div class="row g-4">
            <div class="col-lg-7">
              <section class="card bp-card p-4" aria-labelledby="notifications-heading">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                  <h2 id="notifications-heading" class="h5 fw-bold mb-0">
                    Your notifications
                    @if (unreadCount() > 0) {
                      <span class="badge bg-warning text-dark ms-1">{{ unreadCount() }} unread</span>
                    }
                  </h2>
                  <span class="small text-secondary">Refreshes every few seconds</span>
                </div>

                <div class="d-flex flex-wrap align-items-center gap-3 mb-3">
                  <div class="form-check mb-0">
                    <input
                      id="unread-only"
                      class="form-check-input"
                      type="checkbox"
                      [checked]="unreadOnly()"
                      (change)="setUnreadOnly($any($event.target).checked)"
                    />
                    <label class="form-check-label" for="unread-only">Unread only</label>
                  </div>
                  <select
                    class="form-select form-select-sm w-auto"
                    aria-label="Filter by type"
                    [value]="typeFilter()"
                    (change)="setTypeFilter($any($event.target).value)"
                  >
                    <option value="">All types</option>
                    @for (type of typeOptions; track type) {
                      <option [value]="type">{{ typeLabels[type] }}</option>
                    }
                  </select>
                </div>

                @if (listError()) {
                  <div class="alert alert-danger py-2" role="alert">{{ listError() }}</div>
                }
                @if (actionError()) {
                  <div class="alert alert-danger py-2" role="alert">{{ actionError() }}</div>
                }

                @if (!notificationsLoaded()) {
                  <p class="text-secondary mb-0">Loading notifications...</p>
                } @else if (notifications().length === 0) {
                  <p class="text-secondary mb-0">No notifications to show.</p>
                } @else {
                  <ul class="list-unstyled mb-0">
                    @for (item of notifications(); track item.notificationId) {
                      <li class="bp-list-row py-3">
                        <div class="d-flex flex-wrap justify-content-between gap-2">
                          <div class="flex-grow-1">
                            <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                              @if (!item.read) {
                                <span class="badge bg-primary">New</span>
                              }
                              <span class="badge text-bg-light border">{{ typeLabels[item.type] }}</span>
                              <strong>{{ item.title }}</strong>
                            </div>
                            <p class="mb-1">{{ item.message }}</p>
                            <span class="small text-secondary">{{ item.createdAt | date: 'medium' }}</span>
                          </div>
                          <div class="d-flex flex-column gap-2 align-items-stretch">
                            @if (!item.read) {
                              <button type="button" class="btn btn-sm btn-outline-primary" (click)="markRead(item.notificationId)">
                                Mark as read
                              </button>
                            }
                            @if (item.applicationId) {
                              <button type="button" class="btn btn-sm btn-outline-secondary" (click)="trackApplication(item.applicationId)">
                                Track application
                              </button>
                            }
                          </div>
                        </div>
                      </li>
                    }
                  </ul>
                }
              </section>
            </div>

            <div class="col-lg-5">
              <section class="card bp-card p-4 mb-4" aria-labelledby="track-heading">
                <h2 id="track-heading" class="h5 fw-bold">Track an application</h2>
                <form [formGroup]="trackForm" (ngSubmit)="onTrackSubmit()" novalidate>
                  <label class="form-label" for="track-id">Application ID</label>
                  <div class="input-group mb-1">
                    <input
                      id="track-id"
                      class="form-control"
                      formControlName="applicationId"
                      placeholder="Paste the application ID"
                      autocomplete="off"
                    />
                    <button type="submit" class="btn btn-primary">Check status</button>
                  </div>
                  @if (trackForm.controls.applicationId.touched && trackForm.controls.applicationId.invalid) {
                    <div class="text-danger small">Enter a valid application ID.</div>
                  }
                </form>

                @if (statusError()) {
                  <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ statusError() }}</div>
                }

                @if (status(); as s) {
                  <div class="mt-3">
                    <p class="mb-1">
                      Status:
                      <span class="badge bp-badge-type">{{ statusLabels[s.status] }}</span>
                      @if (s.priority === 'URGENT') {
                        <span class="badge bg-danger ms-1">Urgent</span>
                      }
                    </p>
                    <p class="mb-2"><strong>Next step:</strong> {{ s.nextStep }}</p>

                    @if (s.pendingItems.length > 0) {
                      <p class="fw-semibold mb-1">Pending</p>
                      <ul class="mb-3">
                        @for (pending of s.pendingItems; track pending) {
                          <li>{{ pending }}</li>
                        }
                      </ul>
                    }

                    @if (s.documents.length > 0) {
                      <p class="fw-semibold mb-1">Documents</p>
                      <ul class="list-unstyled mb-2">
                        @for (doc of s.documents; track doc.documentId) {
                          <li class="border rounded p-2 mb-2">
                            <div class="d-flex justify-content-between align-items-center gap-2">
                              <strong>{{ documentLabels[doc.documentType] }}</strong>
                              <span class="badge" [class.bg-success]="doc.validationStatus === 'VALID'"
                                [class.bg-warning]="doc.validationStatus === 'NEEDS_REVIEW'"
                                [class.bg-danger]="doc.validationStatus === 'INVALID'"
                                [class.text-dark]="doc.validationStatus === 'NEEDS_REVIEW'">
                                {{ validationLabels[doc.validationStatus] }}
                              </span>
                            </div>
                            @if (doc.issues.length > 0) {
                              <ul class="small text-danger mb-0 mt-1">
                                @for (issue of doc.issues; track issue) {
                                  <li>{{ issue }}</li>
                                }
                              </ul>
                            }
                          </li>
                        }
                      </ul>
                    }

                    <p class="small text-secondary mb-0">Updated {{ s.updatedAt | date: 'medium' }}</p>
                  </div>
                }
              </section>

              <section class="card bp-card p-4" aria-labelledby="priority-heading">
                <h2 id="priority-heading" class="h5 fw-bold">Flag an urgent need</h2>
                <p class="small text-secondary">
                  Urgent applications get faster alerts and alternative suggestions, such as a pre-approved top-up or an
                  overdraft facility.
                </p>

                @if (!trackingId()) {
                  <p class="text-secondary mb-0">Track an application above to flag it as urgent.</p>
                } @else {
                  <form [formGroup]="priorityForm" (ngSubmit)="onPrioritySubmit()" novalidate>
                    <div class="mb-3">
                      <label class="form-label" for="priority">Priority</label>
                      <select id="priority" class="form-select" formControlName="priority">
                        <option value="NORMAL">Normal</option>
                        <option value="URGENT">Urgent</option>
                      </select>
                    </div>
                    <div class="mb-3">
                      <label class="form-label" for="priority-reason">Reason (optional)</label>
                      <input
                        id="priority-reason"
                        class="form-control"
                        formControlName="reason"
                        maxlength="255"
                        placeholder="For example, medical emergency"
                      />
                    </div>
                    <div class="mb-3">
                      <label class="form-label" for="priority-deadline">Deadline (optional)</label>
                      <input
                        id="priority-deadline"
                        type="date"
                        class="form-control"
                        formControlName="deadline"
                        [min]="minDeadline"
                      />
                      @if (priorityForm.controls.deadline.errors?.['pastDate']) {
                        <div class="text-danger small">The deadline must be today or a later date.</div>
                      }
                    </div>
                    <button type="submit" class="btn btn-primary" [disabled]="prioritySaving()">
                      {{ prioritySaving() ? 'Saving...' : 'Save priority' }}
                    </button>
                  </form>
                }

                @if (priorityError()) {
                  <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ priorityError() }}</div>
                }

                @if (priorityResult(); as result) {
                  <div class="alert alert-success py-2 mt-3 mb-0">
                    Priority set to {{ result.priority === 'URGENT' ? 'urgent' : 'normal' }}.
                    @if (result.deadline) {
                      Deadline: {{ result.deadline }}.
                    }
                  </div>
                  @if (result.alternativeSuggestions.length > 0) {
                    <p class="fw-semibold mt-3 mb-1">Alternative options</p>
                    <ul class="mb-0">
                      @for (suggestion of result.alternativeSuggestions; track suggestion) {
                        <li>{{ suggestion }}</li>
                      }
                    </ul>
                  }
                }
              </section>
            </div>
          </div>
        }
      </div>
    </main>

    <app-site-footer />
  `,
})
export class NotificationsComponent {
  private readonly api = inject(NotificationApiService);
  private readonly loanApi = inject(LoanApiService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);
  private readonly pollIntervalMs = inject(NOTIFICATION_POLL_INTERVAL_MS);

  readonly profileId = computed(() => this.auth.session()?.profileId ?? null);
  readonly typeOptions: readonly NotificationType[] = NOTIFICATION_TYPES;
  readonly typeLabels = NOTIFICATION_TYPE_LABELS;
  readonly statusLabels = APPLICATION_STATUS_LABELS;
  readonly documentLabels = DOCUMENT_LABELS;
  readonly validationLabels = VALIDATION_LABELS;
  readonly minDeadline = todayIso();

  readonly unreadOnly = signal(false);
  readonly typeFilter = signal<NotificationType | ''>('');
  readonly notifications = signal<AppNotification[]>([]);
  readonly notificationsLoaded = signal(false);
  readonly listError = signal<string | null>(null);
  readonly actionError = signal<string | null>(null);
  readonly unreadCount = computed(() => this.notifications().filter((item) => !item.read).length);

  readonly trackingId = signal<string | null>(null);
  readonly status = signal<ApplicationStatus | null>(null);
  readonly statusError = signal<string | null>(null);

  readonly trackForm = this.fb.nonNullable.group({
    applicationId: ['', [Validators.required, Validators.pattern(UUID_PATTERN)]],
  });

  readonly priorityForm = this.fb.nonNullable.group({
    priority: ['URGENT' as ApplicationPriorityValue],
    reason: ['', [Validators.maxLength(255)]],
    deadline: ['', [notPastDate]],
  });
  readonly priorityResult = signal<PriorityResult | null>(null);
  readonly priorityError = signal<string | null>(null);
  readonly prioritySaving = signal(false);

  private readonly notificationRefresh$ = new Subject<void>();
  private readonly statusRefresh$ = new Subject<void>();

  constructor() {
    // Real-time response: refresh the notification list on a timer, and on demand after each change.
    merge(of(undefined), interval(this.pollIntervalMs), this.notificationRefresh$)
      .pipe(
        switchMap(() => {
          const profileId = this.profileId();
          if (!profileId) {
            return EMPTY;
          }
          return this.api
            .listNotifications(profileId, { unreadOnly: this.unreadOnly(), type: this.typeFilter() || null })
            .pipe(
              catchError((error: unknown) => {
                this.listError.set(apiErrorMessage(error, 'We could not load your notifications. Please try again.'));
                return EMPTY;
              }),
            );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((items) => {
        this.notifications.set(items);
        this.notificationsLoaded.set(true);
        this.listError.set(null);
      });

    // Document analysis and status tracking for the application currently being tracked.
    merge(of(undefined), interval(this.pollIntervalMs), this.statusRefresh$)
      .pipe(
        filter(() => this.trackingId() !== null),
        switchMap(() => {
          const applicationId = this.trackingId();
          if (!applicationId) {
            return EMPTY;
          }
          return this.loanApi.getStatus(applicationId).pipe(
            catchError((error: unknown) => {
              this.statusError.set(apiErrorMessage(error, 'We could not load the status of this application.'));
              return EMPTY;
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.status.set(result);
        this.statusError.set(null);
      });
  }

  setUnreadOnly(value: boolean): void {
    this.unreadOnly.set(value);
    this.notificationRefresh$.next();
  }

  setTypeFilter(value: string): void {
    this.typeFilter.set(value as NotificationType | '');
    this.notificationRefresh$.next();
  }

  markRead(notificationId: string): void {
    this.actionError.set(null);
    this.api.markRead(notificationId).subscribe({
      next: (updated) => {
        this.notifications.update((items) =>
          items.map((item) => (item.notificationId === updated.notificationId ? updated : item)),
        );
      },
      error: (error: unknown) => {
        this.actionError.set(apiErrorMessage(error, 'We could not mark this notification as read.'));
      },
    });
  }

  trackApplication(applicationId: string | null): void {
    if (!applicationId) {
      return;
    }
    this.trackingId.set(applicationId);
    this.trackForm.setValue({ applicationId });
    this.status.set(null);
    this.statusError.set(null);
    this.priorityResult.set(null);
    this.priorityError.set(null);
    this.statusRefresh$.next();
  }

  onTrackSubmit(): void {
    if (this.trackForm.invalid) {
      this.trackForm.markAllAsTouched();
      return;
    }
    this.trackApplication(this.trackForm.getRawValue().applicationId.trim());
  }

  onPrioritySubmit(): void {
    const applicationId = this.trackingId();
    if (!applicationId) {
      this.priorityError.set('Track an application first.');
      return;
    }
    if (this.priorityForm.invalid) {
      this.priorityForm.markAllAsTouched();
      return;
    }

    const value = this.priorityForm.getRawValue();
    const request: SetPriorityRequest = {
      priority: value.priority,
      reason: value.reason.trim() || undefined,
      deadline: value.deadline || undefined,
    };

    this.prioritySaving.set(true);
    this.priorityError.set(null);
    this.api.setPriority(applicationId, request).subscribe({
      next: (result) => {
        this.priorityResult.set(result);
        this.prioritySaving.set(false);
        this.statusRefresh$.next();
        this.notificationRefresh$.next();
      },
      error: (error: unknown) => {
        this.priorityError.set(apiErrorMessage(error, 'We could not update the priority. Please try again.'));
        this.prioritySaving.set(false);
      },
    });
  }
}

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
import {
  ApplicationStatus,
  ApplicationStatusValue,
  DOCUMENT_LABELS,
  VALIDATION_LABELS,
} from '../../core/loan/loan.models';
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

/** Order of the application lifecycle shown in the progress tracker. */
const PIPELINE: readonly ApplicationStatusValue[] = ['DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'DISBURSED'];

/** Colour accent for each notification type. */
const TYPE_ACCENTS: Record<NotificationType, string> = {
  EMI_REMINDER: 'bp-accent-emi',
  KYC_RENEWAL: 'bp-accent-kyc',
  DOCUMENT_REQUEST: 'bp-accent-document',
  STATUS_UPDATE: 'bp-accent-status',
  URGENT_ALERT: 'bp-accent-urgent',
};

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
  styles: [
    `
      .bp-hero {
        background: linear-gradient(135deg, var(--bp-primary) 0%, var(--bp-primary-dark) 100%);
        border-bottom: 4px solid var(--bp-accent);
        border-radius: 1rem;
        color: #fff;
      }
      .bp-hero .btn-outline-light:hover {
        color: var(--bp-primary-dark);
      }
      .bp-hero .bp-section-title,
      .bp-hero p {
        color: rgba(255, 255, 255, 0.9);
      }
      .bp-hero h1 {
        color: #fff;
      }
      .bp-stat {
        background: rgba(255, 255, 255, 0.16);
        border: 1px solid rgba(255, 255, 255, 0.35);
        border-radius: 0.75rem;
        color: #fff;
        padding: 0.75rem 1rem;
        min-width: 7rem;
      }
      .bp-stat-value {
        color: #fff;
        font-size: 1.5rem;
        font-weight: 700;
        line-height: 1.1;
      }
      .bp-stat-label {
        color: rgba(255, 255, 255, 0.92);
        font-size: 0.8rem;
        font-weight: 600;
      }
      .bp-panel {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 1rem;
        box-shadow: 0 6px 20px rgba(11, 61, 145, 0.06);
        height: 100%;
      }
      .bp-notif {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-left: 4px solid var(--accent, var(--bp-primary));
        border-radius: 0.75rem;
        padding: 1rem;
        transition: box-shadow 0.15s ease, transform 0.15s ease;
      }
      .bp-notif:hover {
        box-shadow: 0 6px 16px rgba(11, 61, 145, 0.1);
      }
      .bp-notif.is-unread {
        background: #f5f8ff;
      }
      .bp-notif-icon {
        align-items: center;
        background: color-mix(in srgb, var(--accent) 14%, white);
        border-radius: 50%;
        color: var(--accent);
        display: inline-flex;
        flex-shrink: 0;
        height: 2.5rem;
        justify-content: center;
        width: 2.5rem;
      }
      .bp-accent-emi { --accent: #7c3aed; }
      .bp-accent-kyc { --accent: #15803d; }
      .bp-accent-document { --accent: #d97706; }
      .bp-accent-status { --accent: #0b3d91; }
      .bp-accent-urgent { --accent: #dc2626; }
      .bp-empty {
        color: var(--bp-muted);
        padding: 2rem 1rem;
        text-align: center;
      }
      .bp-empty-icon {
        align-items: center;
        background: var(--bp-page-bg);
        border-radius: 50%;
        color: var(--bp-primary);
        display: inline-flex;
        height: 3.5rem;
        justify-content: center;
        margin-bottom: 0.75rem;
        width: 3.5rem;
      }
      .bp-pipeline {
        display: flex;
        gap: 0.25rem;
        list-style: none;
        margin: 0 0 1rem;
        padding: 0;
      }
      .bp-pipeline li {
        flex: 1;
        text-align: center;
      }
      .bp-pipeline-bar {
        background: var(--bp-border);
        border-radius: 999px;
        height: 6px;
        margin-bottom: 0.35rem;
      }
      .bp-pipeline li.is-done .bp-pipeline-bar,
      .bp-pipeline li.is-current .bp-pipeline-bar {
        background: var(--bp-primary);
      }
      .bp-pipeline li.is-current .bp-pipeline-bar {
        background: var(--bp-accent);
      }
      .bp-pipeline-label {
        color: var(--bp-muted);
        font-size: 0.72rem;
        line-height: 1.2;
      }
      .bp-pipeline li.is-current .bp-pipeline-label {
        color: var(--bp-text);
        font-weight: 700;
      }
      .bp-doc {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-left: 4px solid #94a3b8;
        border-radius: 0.75rem;
        padding: 0.75rem 1rem;
      }
      .bp-doc-valid { border-left-color: #15803d; }
      .bp-doc-needs-review { border-left-color: #d97706; }
      .bp-doc-invalid { border-left-color: #dc2626; }
      .bp-section-title {
        color: var(--bp-primary-dark);
        font-size: 0.8rem;
        font-weight: 700;
        letter-spacing: 0.06em;
        text-transform: uppercase;
      }
      .bp-live-dot {
        background: #15803d;
        border-radius: 50%;
        box-shadow: 0 0 0 0 rgba(21, 128, 61, 0.6);
        display: inline-block;
        height: 0.5rem;
        width: 0.5rem;
        animation: bp-pulse 1.8s infinite;
      }
      @keyframes bp-pulse {
        0% { box-shadow: 0 0 0 0 rgba(21, 128, 61, 0.55); }
        70% { box-shadow: 0 0 0 7px rgba(21, 128, 61, 0); }
        100% { box-shadow: 0 0 0 0 rgba(21, 128, 61, 0); }
      }
      @media (prefers-reduced-motion: reduce) {
        .bp-live-dot { animation: none; }
        .bp-notif { transition: none; }
      }
      .bp-chip-filter {
        background: var(--bp-page-bg);
        border: 1px solid var(--bp-border);
        border-radius: 999px;
        padding: 0.35rem 0.85rem;
      }
    `,
  ],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <section class="bp-hero p-4 p-md-5 mb-4">
          <div class="d-flex flex-wrap justify-content-between align-items-start gap-3">
            <div>
              <p class="bp-section-title mb-1">Customer service</p>
              <h1 class="h2 fw-bold mb-1">Notifications and status</h1>
              <p class="mb-0">Alerts, application progress and urgent requests in one place.</p>
            </div>
            <a routerLink="/home" class="btn btn-outline-light btn-sm">Back to home</a>
          </div>

          @if (profileId()) {
            <div class="d-flex flex-wrap gap-3 mt-4">
              <div class="bp-stat">
                <div class="bp-stat-value">{{ notifications().length }}</div>
                <div class="bp-stat-label">Notifications</div>
              </div>
              <div class="bp-stat">
                <div class="bp-stat-value">{{ unreadCount() }}</div>
                <div class="bp-stat-label">Unread</div>
              </div>
              <div class="bp-stat">
                <div class="bp-stat-value">{{ status() ? statusLabels[status()!.status] : 'None' }}</div>
                <div class="bp-stat-label">Tracked application</div>
              </div>
            </div>
          }
        </section>

        @if (!profileId()) {
          <section class="bp-panel p-4 text-center">
            <p class="mb-0 text-secondary">Notifications are available to customer accounts.</p>
          </section>
        } @else {
          <div class="row g-4">
            <div class="col-lg-7">
              <section class="bp-panel p-4" aria-labelledby="notifications-heading">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                  <h2 id="notifications-heading" class="h5 fw-bold mb-0">
                    Your notifications
                    @if (unreadCount() > 0) {
                      <span class="badge rounded-pill bg-warning text-dark ms-1">{{ unreadCount() }} unread</span>
                    }
                  </h2>
                  <span class="small text-secondary d-flex align-items-center gap-1">
                    <span class="bp-live-dot"></span> Live, refreshes every few seconds
                  </span>
                </div>

                <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
                  <div class="form-check bp-chip-filter mb-0">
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
                    class="form-select form-select-sm w-auto rounded-pill"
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
                  <div class="bp-empty">
                    <span class="bp-empty-icon" aria-hidden="true">
                      <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.7 21a2 2 0 0 1-3.4 0"/></svg>
                    </span>
                    <p class="fw-semibold mb-1">No notifications to show</p>
                    <p class="small mb-0">New alerts about your loans, documents and EMIs will appear here.</p>
                  </div>
                } @else {
                  <ul class="list-unstyled d-grid gap-3 mb-0">
                    @for (item of notifications(); track item.notificationId) {
                      <li [class]="'bp-notif ' + accentClass(item.type) + (item.read ? '' : ' is-unread')">
                        <div class="d-flex gap-3">
                          <span class="bp-notif-icon" aria-hidden="true">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.7 21a2 2 0 0 1-3.4 0"/></svg>
                          </span>
                          <div class="flex-grow-1" style="min-width: 0">
                            <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                              <strong>{{ item.title }}</strong>
                              @if (!item.read) {
                                <span class="badge bg-primary">New</span>
                              }
                              <span class="badge rounded-pill text-bg-light border">{{ typeLabels[item.type] }}</span>
                            </div>
                            <p class="mb-2">{{ item.message }}</p>
                            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2">
                              <span class="small text-secondary">{{ item.createdAt | date: 'medium' }}</span>
                              <div class="d-flex flex-wrap gap-2">
                                @if (!item.read) {
                                  <button type="button" class="btn btn-sm btn-outline-primary" (click)="markRead(item.notificationId)">
                                    Mark as read
                                  </button>
                                }
                                @if (item.applicationId) {
                                  <button type="button" class="btn btn-sm btn-primary" (click)="trackApplication(item.applicationId)">
                                    Track application
                                  </button>
                                }
                              </div>
                            </div>
                          </div>
                        </div>
                      </li>
                    }
                  </ul>
                }
              </section>
            </div>

            <div class="col-lg-5 d-grid gap-4 align-content-start">
              <section class="bp-panel p-4" aria-labelledby="track-heading">
                <h2 id="track-heading" class="h5 fw-bold mb-3">Track an application</h2>
                <form [formGroup]="trackForm" (ngSubmit)="onTrackSubmit()" novalidate>
                  <label class="form-label small text-secondary" for="track-id">Application ID</label>
                  <div class="input-group">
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
                    <div class="text-danger small mt-1">Enter a valid application ID.</div>
                  }
                </form>

                @if (statusError()) {
                  <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ statusError() }}</div>
                }

                @if (status(); as s) {
                  <div class="mt-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                      <span class="badge bp-badge-type fs-6">{{ statusLabels[s.status] }}</span>
                      @if (s.priority === 'URGENT') {
                        <span class="badge bg-danger">Urgent</span>
                      }
                    </div>

                    @if (currentStepIndex() >= 0) {
                      <ol class="bp-pipeline" aria-label="Application progress">
                        @for (step of pipeline; track step; let i = $index) {
                          <li [class.is-done]="i < currentStepIndex()" [class.is-current]="i === currentStepIndex()">
                            <div class="bp-pipeline-bar"></div>
                            <span class="bp-pipeline-label">{{ statusLabels[step] }}</span>
                          </li>
                        }
                      </ol>
                    }

                    <div class="rounded-3 p-3 mb-3" style="background: var(--bp-page-bg)">
                      <p class="small text-secondary mb-1">Next step</p>
                      <p class="mb-0 fw-semibold">{{ s.nextStep }}</p>
                    </div>

                    @if (s.pendingItems.length > 0) {
                      <p class="bp-section-title mb-2">Pending</p>
                      <ul class="mb-3 ps-3">
                        @for (pending of s.pendingItems; track pending) {
                          <li>{{ pending }}</li>
                        }
                      </ul>
                    }

                    @if (s.documents.length > 0) {
                      <p class="bp-section-title mb-2">Documents</p>
                      <ul class="list-unstyled d-grid gap-2 mb-3">
                        @for (doc of s.documents; track doc.documentId) {
                          <li [class]="'bp-doc ' + docClass(doc.validationStatus)">
                            <div class="d-flex justify-content-between align-items-center gap-2">
                              <strong>{{ documentLabels[doc.documentType] }}</strong>
                              <span class="badge rounded-pill" [class.bg-success]="doc.validationStatus === 'VALID'"
                                [class.bg-warning]="doc.validationStatus === 'NEEDS_REVIEW'"
                                [class.text-dark]="doc.validationStatus === 'NEEDS_REVIEW'"
                                [class.bg-danger]="doc.validationStatus === 'INVALID'"
                                [class.bg-secondary]="doc.validationStatus === 'PENDING'">
                                {{ validationLabels[doc.validationStatus] }}
                              </span>
                            </div>
                            @if (doc.issues.length > 0) {
                              <ul class="small text-danger mb-0 mt-2 ps-3">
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

              <section class="bp-panel p-4" aria-labelledby="priority-heading">
                <h2 id="priority-heading" class="h5 fw-bold mb-1">Flag an urgent need</h2>
                <p class="small text-secondary mb-3">
                  Urgent applications get faster alerts and alternative suggestions, such as a pre-approved top-up or an
                  overdraft facility.
                </p>

                @if (!trackingId()) {
                  <div class="bp-empty py-3">
                    <p class="small mb-0">Track an application above to flag it as urgent.</p>
                  </div>
                } @else {
                  <form [formGroup]="priorityForm" (ngSubmit)="onPrioritySubmit()" novalidate>
                    <div class="row g-3">
                      <div class="col-sm-6">
                        <label class="form-label" for="priority">Priority</label>
                        <select id="priority" class="form-select" formControlName="priority">
                          <option value="NORMAL">Normal</option>
                          <option value="URGENT">Urgent</option>
                        </select>
                      </div>
                      <div class="col-sm-6">
                        <label class="form-label" for="priority-deadline">Deadline (optional)</label>
                        <input
                          id="priority-deadline"
                          type="date"
                          class="form-control"
                          formControlName="deadline"
                          [min]="minDeadline"
                        />
                        @if (priorityForm.controls.deadline.errors?.['pastDate']) {
                          <div class="text-danger small mt-1">The deadline must be today or a later date.</div>
                        }
                      </div>
                      <div class="col-12">
                        <label class="form-label" for="priority-reason">Reason (optional)</label>
                        <input
                          id="priority-reason"
                          class="form-control"
                          formControlName="reason"
                          maxlength="255"
                          placeholder="For example, medical emergency"
                        />
                      </div>
                      <div class="col-12">
                        <button type="submit" class="btn btn-primary" [disabled]="prioritySaving()">
                          {{ prioritySaving() ? 'Saving...' : 'Save priority' }}
                        </button>
                      </div>
                    </div>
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
                    <p class="bp-section-title mt-3 mb-2">Alternative options</p>
                    <ul class="mb-0 d-grid gap-2 list-unstyled">
                      @for (suggestion of result.alternativeSuggestions; track suggestion) {
                        <li class="rounded-3 p-2 border small" style="background: var(--bp-page-bg)">{{ suggestion }}</li>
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
  readonly pipeline = PIPELINE;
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
  /** Position of the tracked application in the lifecycle; -1 when unknown (for example REJECTED). */
  readonly currentStepIndex = computed(() => {
    const current = this.status()?.status;
    return current ? PIPELINE.indexOf(current) : -1;
  });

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

  accentClass(type: NotificationType): string {
    return TYPE_ACCENTS[type];
  }

  docClass(validationStatus: string): string {
    switch (validationStatus) {
      case 'VALID':
        return 'bp-doc-valid';
      case 'NEEDS_REVIEW':
        return 'bp-doc-needs-review';
      case 'INVALID':
        return 'bp-doc-invalid';
      default:
        return '';
    }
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

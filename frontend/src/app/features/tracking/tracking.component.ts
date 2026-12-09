import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { LoanApiService } from '../../core/loan/loan-api.service';
import { ApplicationStatus, DOCUMENT_LABELS, DocumentType, VALIDATION_LABELS, ValidationStatus } from '../../core/loan/loan.models';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';
import { apiErrorMessage } from '../loan-journey/api-error-message';

/** Tracking view (flow act 9) - displays application status after submission. */
@Component({
  selector: 'app-tracking',
  standalone: true,
  imports: [RouterLink, DatePipe, SiteHeaderComponent, SiteFooterComponent],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h1 class="h3 fw-bold mb-0">Application Status</h1>
          <div class="d-flex gap-2">
            <a routerLink="/home" class="btn btn-outline-secondary btn-sm">Back to home</a>
            <button type="button" class="btn btn-outline-primary btn-sm" (click)="signOut()">Sign out</button>
          </div>
        </div>

        @if (loading()) {
          <div class="card bp-card p-4">
            <p class="text-secondary mb-0">Loading status...</p>
          </div>
        } @else {
          @if (errorMessage(); as message) {
            <div class="alert alert-danger" role="alert">{{ message }}</div>
          } @else {
            @if (status(); as s) {
              <div class="card bp-card p-4 p-md-5">
                <h2 class="h5 fw-bold mb-3">Your application has been submitted</h2>

                <div class="mb-4">
                  <div class="d-flex align-items-center gap-2 mb-2">
                    <span class="text-secondary">Status:</span>
                    <span class="badge text-bg-primary">{{ s.status }}</span>
                    @if (s.priority === 'URGENT') {
                      <span class="badge text-bg-warning">Urgent</span>
                    }
                  </div>
                  <p class="text-secondary mb-0">{{ s.nextStep }}</p>
                </div>

                @if (s.documents.length > 0) {
                  <section class="mb-4" aria-labelledby="documents-title">
                    <h3 id="documents-title" class="h6 fw-bold mb-2">Uploaded Documents</h3>
                    <ul class="list-group">
                      @for (doc of s.documents; track doc.documentId) {
                        <li class="list-group-item">
                          <div class="d-flex justify-content-between align-items-center gap-2">
                            <span><strong>{{ label(doc.documentType) }}</strong></span>
                            <span class="badge" [class]="badgeClass(doc.validationStatus)">
                              {{ validationLabel(doc.validationStatus) }}
                            </span>
                          </div>
                          @for (issue of doc.issues; track issue) {
                            <div class="text-danger small mt-1">{{ issue }}</div>
                          }
                        </li>
                      }
                    </ul>
                  </section>
                }

                @if (s.pendingItems.length > 0) {
                  <div class="alert alert-warning" role="status">
                    <div class="fw-bold mb-1">Still to do</div>
                    <ul class="mb-0">
                      @for (item of s.pendingItems; track item) {
                        <li>{{ item }}</li>
                      }
                    </ul>
                  </div>
                } @else {
                  <div class="alert alert-success" role="status">
                    All required items are complete. Your application is under review.
                  </div>
                }

                <p class="text-secondary small mb-0">
                  Application ID: <span class="font-monospace">{{ applicationId() }}</span>
                  · Updated {{ s.updatedAt | date: 'medium' }}
                </p>
              </div>
            }
          }
        }
      </div>
    </main>

    <app-site-footer />
  `,
})
export class TrackingComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly api = inject(LoanApiService);
  private readonly auth = inject(AuthService);

  readonly applicationId = signal<string>('');
  readonly status = signal<ApplicationStatus | null>(null);
  readonly loading = signal(true);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    const appId = this.route.snapshot.paramMap.get('applicationId');
    if (!appId) {
      this.errorMessage.set('No application ID provided.');
      this.loading.set(false);
      return;
    }

    this.applicationId.set(appId);
    this.loadStatus(appId);
  }

  private loadStatus(applicationId: string): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.api.getStatus(applicationId).subscribe({
      next: (status) => {
        this.status.set(status);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(apiErrorMessage(error, 'We could not load the application status. Please try again.'));
        this.loading.set(false);
      },
    });
  }

  label = (type: DocumentType): string => DOCUMENT_LABELS[type];
  validationLabel = (status: ValidationStatus): string => VALIDATION_LABELS[status];

  badgeClass(status: ValidationStatus): string {
    const classes: Record<ValidationStatus, string> = {
      VALID: 'text-bg-success',
      INVALID: 'text-bg-danger',
      NEEDS_REVIEW: 'text-bg-warning',
      PENDING: 'text-bg-secondary',
    };
    return classes[status];
  }

  signOut(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}

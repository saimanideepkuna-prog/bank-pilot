import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';

import { LoanApiService } from '../../core/loan/loan-api.service';
import { DOCUMENT_LABELS, DocumentType } from '../../core/loan/loan.models';
import { apiErrorMessage } from './api-error-message';
import { LoanJourneyStore } from './loan-journey.store';

interface ConflictError {
  code: string;
  message: string;
}

/** Step 5: submit the application for bank review (POST .../submit). */
@Component({
  selector: 'app-submit-step',
  standalone: true,
  imports: [DatePipe],
  template: `
    @if (store.application(); as app) {
      <h2 class="h5 fw-bold mb-1">Submit your application</h2>
      <p class="text-secondary mb-4">
        Review your application status below and submit for bank review when ready.
      </p>

      @if (store.status(); as status) {
        @if (status.pendingItems.length > 0) {
          <div class="alert alert-warning" role="status">
            <div class="fw-bold mb-2">Please complete the following before submission:</div>
            <ul class="mb-0">
              @for (item of status.pendingItems; track item) {
                <li>{{ item }}</li>
              }
            </ul>
            <button
              type="button"
              class="btn btn-sm btn-outline-primary mt-3"
              (click)="store.goTo(4)"
            >
              ← Back to documents
            </button>
          </div>
        } @else {
          <div class="alert alert-success" role="status">
            <strong>All requirements complete!</strong> Your application is ready for submission.
          </div>
        }

        <section class="mb-4" aria-labelledby="status-title">
          <h3 id="status-title" class="h6 fw-bold">Application Status</h3>
          <div class="card">
            <div class="card-body">
              <div class="row g-3">
                <div class="col-md-6">
                  <div class="text-secondary small">Status</div>
                  <div class="fw-bold">{{ status.status }}</div>
                </div>
                <div class="col-md-6">
                  <div class="text-secondary small">Priority</div>
                  <div>
                    <span class="badge" [class]="status.priority === 'URGENT' ? 'text-bg-warning' : 'text-bg-secondary'">
                      {{ status.priority }}
                    </span>
                  </div>
                </div>
                <div class="col-12">
                  <div class="text-secondary small">Next Step</div>
                  <div>{{ status.nextStep }}</div>
                </div>
                <div class="col-12">
                  <div class="text-secondary small">Last Updated</div>
                  <div>{{ status.updatedAt | date: 'medium' }}</div>
                </div>
              </div>
            </div>
          </div>
        </section>

        @if (status.documents.length > 0) {
          <section class="mb-4" aria-labelledby="documents-title">
            <h3 id="documents-title" class="h6 fw-bold">Uploaded Documents</h3>
            <ul class="list-group">
              @for (doc of status.documents; track doc.documentId) {
                <li class="list-group-item d-flex justify-content-between align-items-center">
                  <span>{{ label(doc.documentType) }}</span>
                  <span class="badge" [class]="badgeClass(doc.validationStatus)">
                    {{ doc.validationStatus }}
                  </span>
                </li>
              }
            </ul>
          </section>
        }

        @if (errorMessage(); as message) {
          <div class="alert alert-danger" role="alert">
            <div class="fw-bold mb-1">Submission Failed</div>
            <div>{{ message }}</div>
            @if (missingDocuments().length > 0) {
              <div class="mt-2">
                <div class="small fw-bold">Missing documents:</div>
                <ul class="mb-0 small">
                  @for (docType of missingDocuments(); track docType) {
                    <li>{{ label(docType) }}</li>
                  }
                </ul>
                <button
                  type="button"
                  class="btn btn-sm btn-outline-primary mt-2"
                  (click)="backToDocuments()"
                >
                  ← Go back to upload documents
                </button>
              </div>
            }
            @if (needsRefresh()) {
              <button
                type="button"
                class="btn btn-sm btn-outline-primary mt-2"
                (click)="refreshStatus()"
              >
                Refresh status
              </button>
            }
          </div>
        }

        @if (successMessage(); as message) {
          <div class="alert alert-success" role="status">
            <div class="fw-bold mb-1">Application Submitted!</div>
            <div>{{ message }}</div>
            <div class="mt-2 small">Redirecting to tracking page...</div>
          </div>
        }

        <div class="d-flex gap-2">
          <button
            type="button"
            class="btn btn-primary"
            [disabled]="submitting() || status.pendingItems.length > 0 || app.status !== 'DRAFT'"
            (click)="submit()"
          >
            {{ submitting() ? 'Submitting...' : 'Submit Application' }}
          </button>
          @if (app.status !== 'DRAFT') {
            <span class="text-secondary align-self-center">
              Application already submitted
            </span>
          }
        </div>
      } @else {
        <p class="text-secondary">Loading application status...</p>
      }
    } @else {
      <p class="text-secondary">Complete the previous steps before submitting your application.</p>
    }
  `,
})
export class SubmitStepComponent implements OnInit {
  readonly store = inject(LoanJourneyStore);
  private readonly api = inject(LoanApiService);
  private readonly router = inject(Router);

  readonly submitting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly missingDocuments = signal<DocumentType[]>([]);
  readonly needsRefresh = signal(false);

  ngOnInit(): void {
    this.refreshStatus();
  }

  label = (type: DocumentType): string => DOCUMENT_LABELS[type];

  badgeClass(status: string): string {
    const classes: Record<string, string> = {
      VALID: 'text-bg-success',
      INVALID: 'text-bg-danger',
      NEEDS_REVIEW: 'text-bg-warning',
      PENDING: 'text-bg-secondary',
    };
    return classes[status] ?? 'text-bg-secondary';
  }

  submit(): void {
    const app = this.store.application();
    if (!app) return;

    this.submitting.set(true);
    this.errorMessage.set(null);
    this.successMessage.set(null);
    this.missingDocuments.set([]);
    this.needsRefresh.set(false);

    this.api.submitApplication(app.applicationId).subscribe({
      next: (updatedApp) => {
        this.store.application.set(updatedApp);
        this.successMessage.set('Your application has been successfully submitted for review.');
        this.submitting.set(false);

        // Navigate to tracking view after a short delay
        setTimeout(() => {
          this.router.navigate(['/tracking', app.applicationId]);
        }, 2000);
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        this.handleSubmissionError(error);
      },
    });
  }

  private handleSubmissionError(error: unknown): void {
    if (error instanceof HttpErrorResponse && error.status === 409) {
      const conflictError = error.error as ConflictError;

      if (conflictError.code === 'DOCUMENTS_MISSING') {
        // Extract missing document types from error message
        const missing = this.extractMissingDocuments(conflictError.message);
        this.missingDocuments.set(missing);
        this.errorMessage.set(conflictError.message || 'Required documents are missing.');
      } else if (conflictError.code === 'APPLICATION_NOT_DRAFT') {
        this.needsRefresh.set(true);
        this.errorMessage.set(conflictError.message || 'Application is not in DRAFT status.');
        this.refreshStatus();
      } else {
        this.errorMessage.set(conflictError.message || 'Cannot submit application at this time.');
      }
    } else {
      this.errorMessage.set(apiErrorMessage(error, 'We could not submit your application. Please try again.'));
    }
  }

  private extractMissingDocuments(message: string): DocumentType[] {
    const docTypes: DocumentType[] = ['ID_PROOF', 'ADDRESS_PROOF', 'SALARY_SLIP', 'BANK_STATEMENT', 'OTHER'];
    const missing: DocumentType[] = [];

    for (const docType of docTypes) {
      if (message.includes(docType)) {
        missing.push(docType);
      }
    }

    return missing;
  }

  refreshStatus(): void {
    const app = this.store.application();
    if (!app) return;

    this.api.getStatus(app.applicationId).subscribe({
      next: (status) => {
        this.store.status.set(status);
      },
      error: (error: unknown) => {
        console.error('Failed to refresh status:', error);
      },
    });
  }

  backToDocuments(): void {
    this.store.goTo(4);
  }
}

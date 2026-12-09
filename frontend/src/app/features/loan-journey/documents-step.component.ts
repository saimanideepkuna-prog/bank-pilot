import { DatePipe } from '@angular/common';
import { Component, ElementRef, OnDestroy, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';

import { LoanApiService } from '../../core/loan/loan-api.service';
import {
  DOCUMENT_LABELS,
  DOCUMENT_TYPES,
  DocumentType,
  VALIDATION_LABELS,
  ValidationStatus,
} from '../../core/loan/loan.models';
import { apiErrorMessage } from './api-error-message';
import { LoanJourneyStore } from './loan-journey.store';

/** The server accepts uploads up to 10 MB (spring.servlet.multipart.max-file-size). */
export const MAX_UPLOAD_BYTES = 10 * 1024 * 1024;

/** Step 4: upload documents (POST .../documents) and show their validation (GET .../status). */
@Component({
  selector: 'app-documents-step',
  standalone: true,
  imports: [ReactiveFormsModule, DatePipe],
  template: `
    @if (store.application(); as app) {
      <h2 class="h5 fw-bold mb-1">Upload your documents</h2>
      <p class="text-secondary mb-4">
        Upload each required document. We check every file and flag anything that needs your attention.
      </p>

      <h3 class="h6 fw-bold">Required documents</h3>
      <ul class="list-group mb-4">
        @for (type of app.requiredDocuments; track type) {
          <li class="list-group-item d-flex justify-content-between align-items-center">
            <span>{{ label(type) }}</span>
            @if (statusOf(type); as status) {
              <span class="badge" [class]="badgeClass(status)">{{ validationLabel(status) }}</span>
            } @else {
              <span class="badge text-bg-light border">Not uploaded</span>
            }
          </li>
        }
      </ul>

      <form (submit)="$event.preventDefault(); upload()" novalidate class="bp-result mb-4">
        <h3 class="h6 fw-bold mb-3">Add a document</h3>
        <div class="row g-3 align-items-start">
          <div class="col-md-4">
            <label for="doc-type" class="form-label">Document type</label>
            <select id="doc-type" class="form-select" [formControl]="documentType">
              @for (type of documentTypes; track type) {
                <option [value]="type">{{ label(type) }}</option>
              }
            </select>
          </div>
          <div class="col-md-8">
            <label for="doc-file" class="form-label">File</label>
            <input
              #fileInput
              id="doc-file"
              type="file"
              class="form-control"
              accept=".pdf,.png,.jpg,.jpeg"
              [class.is-invalid]="fileError() !== null"
              (change)="onFileSelected($event)"
              aria-describedby="doc-file-error"
            />
            @if (fileError(); as message) {
              <div id="doc-file-error" class="invalid-feedback d-block">{{ message }}</div>
            } @else {
              <div class="form-text">PDF, PNG or JPG, up to 10 MB.</div>
            }
          </div>
        </div>

        @if (errorMessage(); as message) {
          <div class="alert alert-danger py-2 mt-3 mb-0" role="alert">{{ message }}</div>
        }

        <button type="submit" class="btn btn-primary px-4 mt-3" [disabled]="uploading()">
          {{ uploading() ? 'Uploading…' : 'Upload document' }}
        </button>
      </form>

      @if (store.status(); as status) {
        <section aria-labelledby="uploaded-title">
          <h3 id="uploaded-title" class="h6 fw-bold">Uploaded documents</h3>
          @if (status.documents.length === 0) {
            <p class="text-secondary">Nothing uploaded yet.</p>
          } @else {
            <ul class="list-group mb-4">
              @for (doc of status.documents; track doc.documentId) {
                <li class="list-group-item">
                  <div class="d-flex justify-content-between align-items-center gap-2">
                    <span>
                      <strong>{{ label(doc.documentType) }}</strong>
                      @if (fileName(doc.documentId); as name) {
                        <span class="text-secondary"> · {{ name }}</span>
                      }
                    </span>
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
          }

          @if (status.pendingItems.length > 0) {
            <div class="alert alert-warning" role="status">
              <div class="fw-bold mb-1">Still to do</div>
              <ul class="mb-0">
                @for (item of status.pendingItems; track item) {
                  <li>{{ item }}</li>
                }
              </ul>
            </div>
          } @else {
            <div class="alert alert-success" role="status">
              <div class="fw-bold mb-1">All required documents are uploaded!</div>
              @if (autoNavigating()) {
                <p class="mb-0 mt-2">Proceeding to submission step in 3 seconds...</p>
              }
            </div>
          }
          <p class="text-secondary small mb-0">
            Status: <strong>{{ status.status }}</strong> · {{ status.nextStep }}
            · Updated {{ status.updatedAt | date: 'medium' }}
          </p>
        </section>
      }
    } @else {
      <p class="text-secondary">Create your application first, then upload your documents here.</p>
    }
  `,
})
export class DocumentsStepComponent implements OnInit, OnDestroy {
  protected readonly store = inject(LoanJourneyStore);
  private readonly api = inject(LoanApiService);
  private readonly fileInput = viewChild<ElementRef<HTMLInputElement>>('fileInput');
  private autoNavigateTimeout?: ReturnType<typeof setTimeout>;

  readonly documentTypes = DOCUMENT_TYPES;
  readonly documentType = new FormControl<DocumentType>(this.firstPendingType(), {
    nonNullable: true,
    validators: [Validators.required],
  });
  readonly selectedFile = signal<File | null>(null);
  readonly fileError = signal<string | null>(null);
  readonly uploading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly autoNavigating = signal(false);

  /** Latest validation status per document type, from the status API. */
  private readonly statusByType = computed(() => {
    const map = new Map<DocumentType, ValidationStatus>();
    for (const doc of this.store.status()?.documents ?? []) {
      map.set(doc.documentType, doc.validationStatus);
    }
    return map;
  });

  ngOnInit(): void {
    if (this.store.application()) {
      this.refreshStatus();
    }
  }

  ngOnDestroy(): void {
    if (this.autoNavigateTimeout) {
      clearTimeout(this.autoNavigateTimeout);
    }
  }

  label = (type: DocumentType): string => DOCUMENT_LABELS[type];
  validationLabel = (status: ValidationStatus): string => VALIDATION_LABELS[status];
  statusOf = (type: DocumentType): ValidationStatus | undefined => this.statusByType().get(type);

  fileName(documentId: string): string | undefined {
    return this.store.documents().find((doc) => doc.documentId === documentId)?.fileName;
  }

  badgeClass(status: ValidationStatus): string {
    const classes: Record<ValidationStatus, string> = {
      VALID: 'text-bg-success',
      INVALID: 'text-bg-danger',
      NEEDS_REVIEW: 'text-bg-warning',
      PENDING: 'text-bg-secondary',
    };
    return classes[status];
  }

  onFileSelected(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.item(0) ?? null;
    this.selectedFile.set(file);
    this.fileError.set(file ? fileProblem(file) : null);
    this.errorMessage.set(null);
  }

  upload(): void {
    const app = this.store.application();
    const file = this.selectedFile();
    if (!app) return;
    if (!file) {
      this.fileError.set('Choose a file to upload.');
      return;
    }
    const problem = fileProblem(file);
    if (problem) {
      this.fileError.set(problem);
      return;
    }

    this.uploading.set(true);
    this.errorMessage.set(null);
    this.api.uploadDocument(app.applicationId, this.documentType.value, file).subscribe({
      next: (document) => {
        this.store.documents.update((docs) => [...docs, document]);
        this.clearFile();
        this.uploading.set(false);
        this.refreshStatus();
      },
      error: (error: unknown) => {
        this.errorMessage.set(apiErrorMessage(error, 'We could not upload that document. Please try again.'));
        this.uploading.set(false);
      },
    });
  }

  private refreshStatus(): void {
    const app = this.store.application();
    if (!app) return;
    this.api.getStatus(app.applicationId).subscribe({
      next: (status) => {
        this.store.status.set(status);
        this.documentType.setValue(this.firstPendingType());

        // Auto-navigate to Submit step (step 5) after 3 seconds if all documents are uploaded
        if (status.pendingItems.length === 0 && !this.autoNavigating()) {
          this.autoNavigating.set(true);
          this.autoNavigateTimeout = setTimeout(() => {
            this.store.goTo(5);
          }, 3000);
        }
      },
      error: (error: unknown) =>
        this.errorMessage.set(apiErrorMessage(error, 'We could not load your document status. Please try again.')),
    });
  }

  private clearFile(): void {
    this.selectedFile.set(null);
    this.fileError.set(null);
    const input = this.fileInput()?.nativeElement;
    if (input) input.value = '';
  }

  /** The first required document that has not been uploaded yet, so the customer is led through the list. */
  private firstPendingType(): DocumentType {
    const uploaded = new Set((this.store.status()?.documents ?? []).map((doc) => doc.documentType));
    const required = this.store.application()?.requiredDocuments ?? [];
    return required.find((type) => !uploaded.has(type)) ?? 'OTHER';
  }
}

/** Client-side checks that mirror the server: a file is required, must not be empty and must fit in 10 MB. */
export function fileProblem(file: File): string | null {
  if (file.size === 0) return 'That file is empty. Choose another file.';
  if (file.size > MAX_UPLOAD_BYTES) return 'That file is larger than 10 MB. Choose a smaller file.';
  return null;
}

import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { BookingApiService } from '../../core/booking/booking-api.service';
import { Branch, LOCATION_TYPE_LABELS, LocationType } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';

@Component({
  selector: 'app-branch-search-step',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="card bp-card p-4">
      <h2 class="h4 mb-3">Find Nearby Branches</h2>

      <form [formGroup]="searchForm" (ngSubmit)="search()" class="mb-4">
        <div class="mb-3">
          <label for="pinCode" class="form-label">PIN Code</label>
          <input
            type="text"
            id="pinCode"
            class="form-control"
            formControlName="pinCode"
            placeholder="Enter 6-digit PIN code"
          />
          @if (pinCodeControl.invalid && pinCodeControl.touched) {
            <div class="text-danger small mt-1">PIN code is required (6 digits)</div>
          }
        </div>

        <div class="row mb-3">
          <div class="col-md-6">
            <label for="radiusKm" class="form-label">Radius (km)</label>
            <input
              type="number"
              id="radiusKm"
              class="form-control"
              formControlName="radiusKm"
              placeholder="10"
            />
          </div>
          <div class="col-md-6">
            <label for="locationType" class="form-label">Location Type</label>
            <select id="locationType" class="form-select" formControlName="locationType">
              <option value="">All types</option>
              <option value="BRANCH">Branch</option>
              <option value="ATM">ATM</option>
              <option value="PARTNER_OFFICE">Partner Office</option>
            </select>
          </div>
        </div>

        @if (errorMessage()) {
          <div class="alert alert-danger">{{ errorMessage() }}</div>
        }

        <button type="submit" class="btn btn-primary" [disabled]="isLoading()">
          @if (isLoading()) {
            <span class="spinner-border spinner-border-sm me-2"></span>
          }
          Search Branches
        </button>
      </form>

      @if (branches().length > 0) {
        <div class="mb-3">
          <h3 class="h5">Search Results ({{ branches().length }})</h3>
        </div>
        <div class="list-group">
          @for (branch of branches(); track branch.branchId) {
            <button
              type="button"
              class="list-group-item list-group-item-action"
              [class.active]="store.selectedBranch()?.branchId === branch.branchId"
              (click)="selectBranch(branch)"
            >
              <div class="d-flex w-100 justify-content-between">
                <h5 class="mb-1">{{ branch.name }}</h5>
                <small>{{ branch.distanceKm.toFixed(1) }} km</small>
              </div>
              <p class="mb-1">
                <strong>{{ locationTypeLabel(branch.locationType) }}</strong> - {{ branch.address }}
              </p>
              <div class="d-flex justify-content-between">
                <small>{{ branch.workingHours }}</small>
                <small class="text-muted">PIN: {{ branch.pinCode }}</small>
              </div>
              @if (branch.services.length > 0) {
                <small class="text-muted">Services: {{ branch.services.join(', ') }}</small>
              }
            </button>
          }
        </div>
      } @else if (searchPerformed() && !isLoading()) {
        <div class="alert alert-info">
          No branches found within the specified radius. Try increasing the radius or using a different PIN code.
        </div>
      }

      @if (store.selectedBranch()) {
        <div class="mt-4">
          <button type="button" class="btn btn-success" (click)="store.next()">
            Continue to Officer Selection
          </button>
        </div>
      }
    </div>
  `,
})
export class BranchSearchStepComponent {
  readonly store = inject(BookingStore);
  private readonly bookingApi = inject(BookingApiService);

  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly branches = signal<Branch[]>([]);
  readonly searchPerformed = signal(false);

  readonly searchForm = new FormGroup({
    pinCode: new FormControl('', [Validators.required, Validators.pattern(/^\d{6}$/)]),
    radiusKm: new FormControl<number | null>(10),
    locationType: new FormControl<LocationType | ''>(''),
  });

  get pinCodeControl() {
    return this.searchForm.controls.pinCode;
  }

  search(): void {
    if (this.searchForm.invalid) {
      this.searchForm.markAllAsTouched();
      return;
    }

    const { pinCode, radiusKm, locationType } = this.searchForm.value;

    if (!pinCode) {
      this.errorMessage.set('PIN code is required');
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const params: {
      pinCode?: string;
      radiusKm?: number;
      locationType?: LocationType;
    } = { pinCode };

    if (radiusKm) {
      params.radiusKm = radiusKm;
    }
    if (locationType) {
      params.locationType = locationType as LocationType;
    }

    this.bookingApi.listBranches(params).subscribe({
      next: (results) => {
        this.branches.set(results);
        this.searchPerformed.set(true);
        this.isLoading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.isLoading.set(false);
        this.searchPerformed.set(true);
        if (err.error?.message) {
          this.errorMessage.set(err.error.message);
        } else {
          this.errorMessage.set('Failed to search branches. Please try again.');
        }
      },
    });
  }

  selectBranch(branch: Branch): void {
    this.store.selectedBranch.set(branch);
  }

  locationTypeLabel(type: LocationType): string {
    return LOCATION_TYPE_LABELS[type];
  }
}

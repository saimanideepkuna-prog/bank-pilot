import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { BookingApiService } from '../../core/booking/booking-api.service';
import {
  Officer,
  OFFICER_ROLE_LABELS,
  PRODUCT_CATEGORY_LABELS,
  ProductCategory,
} from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';

@Component({
  selector: 'app-officer-selection-step',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <div class="card bp-card p-4">
      <h2 class="h4 mb-3">Select Loan Officer</h2>

      @if (store.selectedBranch(); as branch) {
        <div class="alert alert-info mb-3">
          <strong>Selected Branch:</strong> {{ branch.name }}<br />
          <small>{{ branch.address }}</small>
        </div>
      }

      <form [formGroup]="filterForm" (ngSubmit)="loadOfficers()" class="mb-4">
        <div class="mb-3">
          <label for="productCategory" class="form-label">Product Category</label>
          <select id="productCategory" class="form-select" formControlName="productCategory">
            <option value="">All categories</option>
            <option value="HOME">Home Loan</option>
            <option value="PERSONAL">Personal Loan</option>
            <option value="BUSINESS">Business Loan</option>
            <option value="VEHICLE">Vehicle Loan</option>
            <option value="EDUCATION">Education Loan</option>
          </select>
          @if (productCategoryControl.invalid && productCategoryControl.touched) {
            <div class="text-danger small mt-1">Product category is required</div>
          }
        </div>

        @if (errorMessage()) {
          <div class="alert alert-danger">{{ errorMessage() }}</div>
        }

        <button type="submit" class="btn btn-primary" [disabled]="isLoading()">
          @if (isLoading()) {
            <span class="spinner-border spinner-border-sm me-2"></span>
          }
          Find Officers
        </button>
      </form>

      @if (officers().length > 0) {
        <div class="mb-3">
          <h3 class="h5">Available Officers ({{ officers().length }})</h3>
        </div>
        <div class="list-group">
          @for (officer of officers(); track officer.officerId) {
            <button
              type="button"
              class="list-group-item list-group-item-action"
              [class.active]="store.selectedOfficer()?.officerId === officer.officerId"
              (click)="selectOfficer(officer)"
            >
              <div class="d-flex w-100 justify-content-between">
                <h5 class="mb-1">{{ officer.name }}</h5>
                <small class="badge bg-primary">{{ roleLabel(officer.role) }}</small>
              </div>
              <p class="mb-1">
                <strong>Branch:</strong> {{ officer.branchName }}
              </p>
              <p class="mb-1">
                <strong>Specializations:</strong>
                @for (spec of officer.specializations; track spec) {
                  <span class="badge bg-secondary me-1">{{ productLabel(spec) }}</span>
                }
              </p>
              <div class="mb-2">
                <small class="text-muted d-block">Email: {{ officer.email }}</small>
                <small class="text-muted d-block">Phone: {{ officer.phone }}</small>
              </div>
              @if (officer.availableSlots.length > 0) {
                <small class="text-success">{{ officer.availableSlots.length }} slots available</small>
              } @else {
                <small class="text-warning">No slots available</small>
              }
            </button>
          }
        </div>
      } @else if (searchPerformed() && !isLoading()) {
        <div class="alert alert-info">
          No officers found matching your criteria. Try selecting a different product category or branch.
        </div>
      }

      <div class="mt-4 d-flex gap-2">
        <button type="button" class="btn btn-outline-secondary" (click)="store.back()">
          Back to Branch Search
        </button>
        @if (store.selectedOfficer()) {
          <button type="button" class="btn btn-success" (click)="store.next()">
            Continue to Booking
          </button>
        }
      </div>
    </div>
  `,
})
export class OfficerSelectionStepComponent implements OnInit {
  readonly store = inject(BookingStore);
  private readonly bookingApi = inject(BookingApiService);

  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly officers = signal<Officer[]>([]);
  readonly searchPerformed = signal(false);

  readonly filterForm = new FormGroup({
    productCategory: new FormControl<ProductCategory | ''>('', Validators.required),
  });

  get productCategoryControl() {
    return this.filterForm.controls.productCategory;
  }

  ngOnInit(): void {
    // Auto-load officers if product category is already set
    if (this.store.productCategory()) {
      this.filterForm.patchValue({ productCategory: this.store.productCategory()! });
      this.loadOfficers();
    }
  }

  loadOfficers(): void {
    if (this.filterForm.invalid) {
      this.filterForm.markAllAsTouched();
      return;
    }

    const branch = this.store.selectedBranch();
    if (!branch) {
      this.errorMessage.set('No branch selected');
      return;
    }

    const { productCategory } = this.filterForm.value;
    if (!productCategory) {
      this.errorMessage.set('Product category is required');
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    // Store the selected product category
    this.store.productCategory.set(productCategory as ProductCategory);

    this.bookingApi
      .listOfficers({
        productCategory: productCategory as ProductCategory,
        branchId: branch.branchId,
      })
      .subscribe({
        next: (results) => {
          this.officers.set(results);
          this.searchPerformed.set(true);
          this.isLoading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.isLoading.set(false);
          this.searchPerformed.set(true);
          if (err.error?.message) {
            this.errorMessage.set(err.error.message);
          } else {
            this.errorMessage.set('Failed to load officers. Please try again.');
          }
        },
      });
  }

  selectOfficer(officer: Officer): void {
    this.store.selectedOfficer.set(officer);
  }

  roleLabel(role: string): string {
    return OFFICER_ROLE_LABELS[role as keyof typeof OFFICER_ROLE_LABELS] || role;
  }

  productLabel(category: ProductCategory): string {
    return PRODUCT_CATEGORY_LABELS[category];
  }
}

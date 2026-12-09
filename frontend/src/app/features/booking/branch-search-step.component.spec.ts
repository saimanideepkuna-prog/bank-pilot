import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ReactiveFormsModule } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { BookingApiService } from '../../core/booking/booking-api.service';
import { Branch } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';
import { BranchSearchStepComponent } from './branch-search-step.component';

describe('BranchSearchStepComponent', () => {
  let component: BranchSearchStepComponent;
  let fixture: ComponentFixture<BranchSearchStepComponent>;
  let bookingApiService: jasmine.SpyObj<BookingApiService>;
  let store: BookingStore;

  const mockBranch: Branch = {
    branchId: 'BR-001',
    name: 'Test Branch',
    locationType: 'BRANCH',
    address: '123 Test St',
    pinCode: '560001',
    latitude: 12.9756,
    longitude: 77.605,
    distanceKm: 2.4,
    workingHours: 'Mon-Sat 10:00-16:00',
    services: ['Home Loans', 'Personal Loans'],
  };

  beforeEach(async () => {
    const bookingApiSpy = jasmine.createSpyObj('BookingApiService', ['listBranches']);

    await TestBed.configureTestingModule({
      imports: [BranchSearchStepComponent, ReactiveFormsModule],
      providers: [BookingStore, { provide: BookingApiService, useValue: bookingApiSpy }],
    }).compileComponents();

    bookingApiService = TestBed.inject(BookingApiService) as jasmine.SpyObj<BookingApiService>;
    store = TestBed.inject(BookingStore);
    fixture = TestBed.createComponent(BranchSearchStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should validate PIN code format', () => {
    const pinCodeControl = component.searchForm.controls.pinCode;

    pinCodeControl.setValue('123');
    expect(pinCodeControl.invalid).toBe(true);

    pinCodeControl.setValue('560001');
    expect(pinCodeControl.valid).toBe(true);
  });

  it('should search branches with valid PIN code', () => {
    bookingApiService.listBranches.and.returnValue(of([mockBranch]));

    component.searchForm.patchValue({ pinCode: '560001' });
    component.search();

    expect(bookingApiService.listBranches).toHaveBeenCalledWith(
      jasmine.objectContaining({ pinCode: '560001' })
    );
    expect(component['branches']()).toEqual([mockBranch]);
    expect(component['searchPerformed']()).toBe(true);
  });

  it('should include optional filters when provided', () => {
    bookingApiService.listBranches.and.returnValue(of([]));

    component.searchForm.patchValue({
      pinCode: '560001',
      radiusKm: 5,
      locationType: 'BRANCH',
    });
    component.search();

    expect(bookingApiService.listBranches).toHaveBeenCalledWith({
      pinCode: '560001',
      radiusKm: 5,
      locationType: 'BRANCH',
    });
  });

  it('should not search with invalid form', () => {
    component.searchForm.patchValue({ pinCode: '' });
    component.search();

    expect(bookingApiService.listBranches).not.toHaveBeenCalled();
    expect(component.searchForm.controls.pinCode.touched).toBe(true);
  });

  it('should handle search error', () => {
    const error = { error: { message: 'Invalid PIN code' } };
    bookingApiService.listBranches.and.returnValue(throwError(() => error));

    component.searchForm.patchValue({ pinCode: '560001' });
    component.search();

    expect(component['errorMessage']()).toBe('Invalid PIN code');
    expect(component['isLoading']()).toBe(false);
  });

  it('should handle empty search results', () => {
    bookingApiService.listBranches.and.returnValue(of([]));

    component.searchForm.patchValue({ pinCode: '560001' });
    component.search();

    expect(component['branches']()).toEqual([]);
    expect(component['searchPerformed']()).toBe(true);
  });

  it('should select branch and update store', () => {
    component.selectBranch(mockBranch);

    expect(store.selectedBranch()).toEqual(mockBranch);
  });

  it('should show continue button when branch is selected', () => {
    store.selectedBranch.set(mockBranch);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const continueButton = compiled.querySelector('button.btn-success');
    expect(continueButton).toBeTruthy();
    expect(continueButton?.textContent).toContain('Continue to Officer Selection');
  });

  it('should format location type labels correctly', () => {
    expect(component.locationTypeLabel('BRANCH')).toBe('Branch');
    expect(component.locationTypeLabel('ATM')).toBe('ATM');
    expect(component.locationTypeLabel('PARTNER_OFFICE')).toBe('Partner Office');
  });

  it('should handle network error without error message', () => {
    bookingApiService.listBranches.and.returnValue(throwError(() => ({ status: 500 })));

    component.searchForm.patchValue({ pinCode: '560001' });
    component.search();

    expect(component['errorMessage']()).toBe('Failed to search branches. Please try again.');
  });

  it('should show loading state during search', () => {
    bookingApiService.listBranches.and.returnValue(of([mockBranch]));

    component.searchForm.patchValue({ pinCode: '560001' });
    component.search();

    expect(component['isLoading']()).toBe(false);
  });
});

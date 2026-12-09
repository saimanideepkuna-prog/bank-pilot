import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ReactiveFormsModule } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { BookingApiService } from '../../core/booking/booking-api.service';
import { Branch, Officer } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';
import { OfficerSelectionStepComponent } from './officer-selection-step.component';

describe('OfficerSelectionStepComponent', () => {
  let component: OfficerSelectionStepComponent;
  let fixture: ComponentFixture<OfficerSelectionStepComponent>;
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
    services: ['Home Loans'],
  };

  const mockOfficer: Officer = {
    officerId: 'OFF-101',
    name: 'Test Officer',
    role: 'LOAN_OFFICER',
    specializations: ['HOME', 'PERSONAL'],
    branchId: 'BR-001',
    branchName: 'Test Branch',
    email: 'test@example.com',
    phone: '+918012345678',
    availableSlots: ['2026-12-10T10:00:00Z', '2026-12-10T11:00:00Z'],
  };

  beforeEach(async () => {
    const bookingApiSpy = jasmine.createSpyObj('BookingApiService', ['listOfficers']);

    await TestBed.configureTestingModule({
      imports: [OfficerSelectionStepComponent, ReactiveFormsModule],
      providers: [BookingStore, { provide: BookingApiService, useValue: bookingApiSpy }],
    }).compileComponents();

    bookingApiService = TestBed.inject(BookingApiService) as jasmine.SpyObj<BookingApiService>;
    store = TestBed.inject(BookingStore);
    store.selectedBranch.set(mockBranch);
    fixture = TestBed.createComponent(OfficerSelectionStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should require product category', () => {
    const categoryControl = component.filterForm.controls.productCategory;

    categoryControl.setValue('');
    expect(categoryControl.invalid).toBe(true);

    categoryControl.setValue('HOME');
    expect(categoryControl.valid).toBe(true);
  });

  it('should load officers with product category and branch', () => {
    bookingApiService.listOfficers.and.returnValue(of([mockOfficer]));

    component.filterForm.patchValue({ productCategory: 'HOME' });
    component.loadOfficers();

    expect(bookingApiService.listOfficers).toHaveBeenCalledWith({
      productCategory: 'HOME',
      branchId: 'BR-001',
    });
    expect(component['officers']()).toEqual([mockOfficer]);
    expect(store.productCategory()).toBe('HOME');
  });

  it('should not load officers without branch', () => {
    store.selectedBranch.set(null);
    component.filterForm.patchValue({ productCategory: 'HOME' });
    component.loadOfficers();

    expect(bookingApiService.listOfficers).not.toHaveBeenCalled();
    expect(component['errorMessage']()).toBe('No branch selected');
  });

  it('should not load officers with invalid form', () => {
    component.filterForm.patchValue({ productCategory: '' });
    component.loadOfficers();

    expect(bookingApiService.listOfficers).not.toHaveBeenCalled();
    expect(component.filterForm.controls.productCategory.touched).toBe(true);
  });

  it('should handle load error', () => {
    const error = { error: { message: 'No officers found' } };
    bookingApiService.listOfficers.and.returnValue(throwError(() => error));

    component.filterForm.patchValue({ productCategory: 'HOME' });
    component.loadOfficers();

    expect(component['errorMessage']()).toBe('No officers found');
    expect(component['isLoading']()).toBe(false);
  });

  it('should handle empty officer list', () => {
    bookingApiService.listOfficers.and.returnValue(of([]));

    component.filterForm.patchValue({ productCategory: 'HOME' });
    component.loadOfficers();

    expect(component['officers']()).toEqual([]);
    expect(component['searchPerformed']()).toBe(true);
  });

  it('should select officer and update store', () => {
    component.selectOfficer(mockOfficer);

    expect(store.selectedOfficer()).toEqual(mockOfficer);
  });

  it('should auto-load officers if product category is preset', () => {
    bookingApiService.listOfficers.and.returnValue(of([mockOfficer]));
    store.productCategory.set('HOME');

    component.ngOnInit();

    expect(component.filterForm.value.productCategory).toBe('HOME');
    expect(bookingApiService.listOfficers).toHaveBeenCalled();
  });

  it('should format role labels correctly', () => {
    expect(component.roleLabel('LOAN_OFFICER')).toBe('Loan Officer');
    expect(component.roleLabel('RELATIONSHIP_MANAGER')).toBe('Relationship Manager');
  });

  it('should format product category labels correctly', () => {
    expect(component.productLabel('HOME')).toBe('Home Loan');
    expect(component.productLabel('PERSONAL')).toBe('Personal Loan');
  });

  it('should navigate back to branch search', () => {
    spyOn(store, 'back');
    component.store.back();
    expect(store.back).toHaveBeenCalled();
  });

  it('should handle network error without message', () => {
    bookingApiService.listOfficers.and.returnValue(throwError(() => ({ status: 500 })));

    component.filterForm.patchValue({ productCategory: 'HOME' });
    component.loadOfficers();

    expect(component['errorMessage']()).toBe('Failed to load officers. Please try again.');
  });

  it('should not auto-load officers when product category is not set', () => {
    store.productCategory.set(null);

    component.ngOnInit();

    expect(bookingApiService.listOfficers).not.toHaveBeenCalled();
  });

  it('should handle loadOfficers with missing product category value', () => {
    component.filterForm.patchValue({ productCategory: '' });
    component.loadOfficers();

    expect(bookingApiService.listOfficers).not.toHaveBeenCalled();
    expect(component.filterForm.controls.productCategory.touched).toBe(true);
  });

  it('should navigate back when store.back is called', () => {
    store.currentStep.set(2);
    component.store.back();
    expect(store.currentStep()).toBe(1);
  });

  it('should continue to next step when officer is selected', () => {
    store.selectedBranch.set(mockBranch);
    store.selectedOfficer.set(mockOfficer);
    spyOn(store, 'next');

    component.store.next();

    expect(store.next).toHaveBeenCalled();
  });
});

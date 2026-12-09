import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { BookingComponent } from './booking.component';
import { BookingStore, BOOKING_STEPS } from './booking.store';
import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { AuthSession } from '../../core/auth/auth.models';

describe('BookingComponent', () => {
  let component: BookingComponent;
  let fixture: ComponentFixture<BookingComponent>;
  let store: BookingStore;

  const mockSession: AuthSession = {
    userId: 'user-123',
    userType: 'CUSTOMER',
    username: 'testuser',
    apiKey: 'test-key',
    profileId: 'prof-123',
  };

  beforeEach(async () => {
    const authServiceStub = {
      session: jasmine.createSpy('session').and.returnValue(mockSession),
    };

    await TestBed.configureTestingModule({
      imports: [BookingComponent],
      providers: [
        BookingStore,
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: 'http://test-api' },
        { provide: AuthService, useValue: authServiceStub },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(BookingComponent);
    component = fixture.componentInstance;
    store = TestBed.inject(BookingStore);
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should start at step 1', () => {
    expect(store.currentStep()).toBe(1);
  });

  it('should display stepper with all steps', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    const steps = compiled.querySelectorAll('.arrow-tab');

    expect(steps.length).toBe(4);
    expect(BOOKING_STEPS.length).toBe(4);
  });

  it('should show branch search step by default', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('app-branch-search-step')).toBeTruthy();
  });

  it('should navigate to step 2 when branch is selected', async () => {
    store.selectedBranch.set({
      branchId: 'BR-001',
      name: 'Test Branch',
      locationType: 'BRANCH',
      address: 'Test Address',
      pinCode: '560001',
      latitude: 12.9756,
      longitude: 77.605,
      distanceKm: 2.4,
      workingHours: 'Mon-Sat 10:00-16:00',
      services: ['Home Loans'],
    });
    store.goTo(2);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('app-officer-selection-step')).toBeTruthy();
    expect(store.currentStep()).toBe(2);
  });

  it('should navigate to step 3 when officer is selected', async () => {
    store.selectedBranch.set({
      branchId: 'BR-001',
      name: 'Test Branch',
      locationType: 'BRANCH',
      address: 'Test Address',
      pinCode: '560001',
      latitude: 12.9756,
      longitude: 77.605,
      distanceKm: 2.4,
      workingHours: 'Mon-Sat 10:00-16:00',
      services: ['Home Loans'],
    });
    store.selectedOfficer.set({
      officerId: 'OFF-101',
      name: 'Test Officer',
      role: 'LOAN_OFFICER',
      specializations: ['HOME'],
      branchId: 'BR-001',
      branchName: 'Test Branch',
      email: 'test@example.com',
      phone: '+918012345678',
      availableSlots: ['2026-12-10T10:00:00Z'],
    });
    store.goTo(3);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('app-booking-details-step')).toBeTruthy();
    expect(store.currentStep()).toBe(3);
  });

  it('should navigate to step 4 when booking is created', async () => {
    store.booking.set({
      bookingId: 'booking-123',
      profileId: 'prof-123',
      officerId: 'OFF-101',
      applicationId: null,
      mode: 'VIDEO',
      slotStart: '2026-12-10T10:00:00Z',
      status: 'CONFIRMED',
      meetingLink: 'https://meet.example.com/abc',
      branchId: null,
    });
    store.goTo(4);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('app-confirmation-step')).toBeTruthy();
    expect(store.currentStep()).toBe(4);
  });

  it('should mark steps as complete when data is available', () => {
    store.selectedBranch.set({
      branchId: 'BR-001',
      name: 'Test Branch',
      locationType: 'BRANCH',
      address: 'Test Address',
      pinCode: '560001',
      latitude: 12.9756,
      longitude: 77.605,
      distanceKm: 2.4,
      workingHours: 'Mon-Sat 10:00-16:00',
      services: ['Home Loans'],
    });
    fixture.detectChanges();

    expect(store.isComplete(1)).toBe(true);
    expect(store.isComplete(2)).toBe(false);
  });

  it('should allow clicking on reachable steps', () => {
    store.selectedBranch.set({
      branchId: 'BR-001',
      name: 'Test Branch',
      locationType: 'BRANCH',
      address: 'Test Address',
      pinCode: '560001',
      latitude: 12.9756,
      longitude: 77.605,
      distanceKm: 2.4,
      workingHours: 'Mon-Sat 10:00-16:00',
      services: ['Home Loans'],
    });
    fixture.detectChanges();

    store.goTo(2);
    expect(store.currentStep()).toBe(2);
  });

  it('should not allow clicking on unreachable steps', () => {
    store.goTo(3);
    expect(store.currentStep()).toBe(1);
  });

  it('should expose steps array', () => {
    expect(component.steps).toBe(BOOKING_STEPS);
    expect(component.steps.length).toBe(4);
  });
});

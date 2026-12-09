import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { Booking, Branch, Officer } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';
import { ConfirmationStepComponent } from './confirmation-step.component';

describe('ConfirmationStepComponent', () => {
  let component: ConfirmationStepComponent;
  let fixture: ComponentFixture<ConfirmationStepComponent>;
  let router: jasmine.SpyObj<Router>;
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
    specializations: ['HOME'],
    branchId: 'BR-001',
    branchName: 'Test Branch',
    email: 'test@example.com',
    phone: '+918012345678',
    availableSlots: ['2026-12-10T10:00:00Z'],
  };

  const mockVideoBooking: Booking = {
    bookingId: 'booking-123',
    profileId: 'prof-123',
    officerId: 'OFF-101',
    applicationId: null,
    mode: 'VIDEO',
    slotStart: '2026-12-10T10:00:00Z',
    status: 'CONFIRMED',
    meetingLink: 'https://meet.example.com/abc',
    branchId: null,
    topic: 'Home loan',
  };

  const mockBranchVisitBooking: Booking = {
    bookingId: 'booking-124',
    profileId: 'prof-123',
    officerId: 'OFF-101',
    applicationId: null,
    mode: 'BRANCH_VISIT',
    slotStart: '2026-12-10T10:00:00Z',
    status: 'CONFIRMED',
    meetingLink: null,
    branchId: 'BR-001',
  };

  beforeEach(async () => {
    const routerSpy = jasmine.createSpyObj('Router', ['navigate']);

    await TestBed.configureTestingModule({
      imports: [ConfirmationStepComponent],
      providers: [BookingStore, { provide: Router, useValue: routerSpy }],
    }).compileComponents();

    router = TestBed.inject(Router) as jasmine.SpyObj<Router>;
    store = TestBed.inject(BookingStore);
    fixture = TestBed.createComponent(ConfirmationStepComponent);
    component = fixture.componentInstance;
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should display VIDEO booking details', () => {
    store.booking.set(mockVideoBooking);
    store.selectedOfficer.set(mockOfficer);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('booking-123');
    expect(compiled.textContent).toContain('CONFIRMED');
    expect(compiled.textContent).toContain('Video Consultation');
    expect(compiled.textContent).toContain('Home loan');

    const meetingLink = compiled.querySelector('a[href*="meet.example.com"]');
    expect(meetingLink).toBeTruthy();
  });

  it('should display BRANCH_VISIT booking details', () => {
    store.booking.set(mockBranchVisitBooking);
    store.selectedBranch.set(mockBranch);
    store.selectedOfficer.set(mockOfficer);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('booking-124');
    expect(compiled.textContent).toContain('Branch Visit');
    expect(compiled.textContent).toContain('Test Branch');
    expect(compiled.textContent).toContain('123 Test St');
  });

  it('should display officer details', () => {
    store.booking.set(mockVideoBooking);
    store.selectedOfficer.set(mockOfficer);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Test Officer');
    expect(compiled.textContent).toContain('test@example.com');
    expect(compiled.textContent).toContain('+918012345678');
  });

  it('should navigate to home', () => {
    component.goHome();

    expect(router.navigate).toHaveBeenCalledWith(['/home']);
  });

  it('should reset store for another booking', () => {
    store.booking.set(mockVideoBooking);
    spyOn(store, 'reset');

    component.bookAnother();

    expect(store.reset).toHaveBeenCalled();
  });

  it('should format consultation mode labels', () => {
    expect(component.modeLabel('VIDEO')).toBe('Video Consultation');
    expect(component.modeLabel('BRANCH_VISIT')).toBe('Branch Visit');
  });

  it('should format slot timestamp', () => {
    const formatted = component.formatSlot('2026-12-10T10:00:00Z');
    expect(formatted).toContain('December');
    expect(formatted).toContain('10');
  });

  it('should handle invalid slot format', () => {
    const formatted = component.formatSlot('invalid-date');
    expect(formatted).toBe('Invalid Date');
  });

  it('should show topic when provided', () => {
    store.booking.set(mockVideoBooking);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Topic:');
    expect(compiled.textContent).toContain('Home loan');
  });

  it('should not show topic when not provided', () => {
    store.booking.set({ ...mockVideoBooking, topic: undefined });
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).not.toContain('Topic:');
  });

  it('should show meeting link only for VIDEO mode', () => {
    store.booking.set(mockVideoBooking);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Meeting Link:');
    expect(compiled.querySelector('a[href*="meet.example.com"]')).toBeTruthy();
  });

  it('should show branch details only for BRANCH_VISIT mode', () => {
    store.booking.set(mockBranchVisitBooking);
    store.selectedBranch.set(mockBranch);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Branch:');
    expect(compiled.textContent).toContain('Test Branch');
  });

  it('should handle BRANCH_VISIT mode without selected branch', () => {
    store.booking.set(mockBranchVisitBooking);
    store.selectedBranch.set(null);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Branch:');
    expect(compiled.textContent).toContain('BR-001');
  });

  it('should not show meeting link for BRANCH_VISIT mode', () => {
    store.booking.set(mockBranchVisitBooking);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).not.toContain('Meeting Link:');
    expect(compiled.querySelector('a[href*="meet.example.com"]')).toBeFalsy();
  });

  it('should not show branch details for VIDEO mode', () => {
    store.booking.set(mockVideoBooking);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).not.toContain('Branch:');
  });
});

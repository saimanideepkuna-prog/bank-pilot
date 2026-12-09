import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ReactiveFormsModule } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { AuthSession } from '../../core/auth/auth.models';
import { BookingApiService } from '../../core/booking/booking-api.service';
import { Booking, Branch, Officer } from '../../core/booking/booking.models';
import { BookingStore } from './booking.store';
import { BookingDetailsStepComponent } from './booking-details-step.component';

describe('BookingDetailsStepComponent', () => {
  let component: BookingDetailsStepComponent;
  let fixture: ComponentFixture<BookingDetailsStepComponent>;
  let bookingApiService: jasmine.SpyObj<BookingApiService>;
  let authService: jasmine.SpyObj<AuthService>;
  let store: BookingStore;

  const mockSession: AuthSession = {
    userId: 'user-123',
    userType: 'CUSTOMER',
    username: 'testuser',
    apiKey: 'test-key',
    profileId: 'prof-123',
  };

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
    availableSlots: ['2026-12-10T10:00:00Z', '2026-12-10T11:00:00Z'],
  };

  const mockBooking: Booking = {
    bookingId: 'booking-123',
    profileId: 'prof-123',
    officerId: 'OFF-101',
    applicationId: null,
    mode: 'VIDEO',
    slotStart: '2026-12-10T10:00:00Z',
    status: 'CONFIRMED',
    meetingLink: 'https://meet.example.com/abc',
    branchId: null,
    topic: 'Test topic',
  };

  beforeEach(async () => {
    const bookingApiSpy = jasmine.createSpyObj('BookingApiService', ['createBooking', 'listOfficers']);
    const authSpy = jasmine.createSpyObj('AuthService', [], { session: jasmine.createSpy().and.returnValue(mockSession) });

    await TestBed.configureTestingModule({
      imports: [BookingDetailsStepComponent, ReactiveFormsModule],
      providers: [
        BookingStore,
        { provide: BookingApiService, useValue: bookingApiSpy },
        { provide: AuthService, useValue: authSpy },
      ],
    }).compileComponents();

    bookingApiService = TestBed.inject(BookingApiService) as jasmine.SpyObj<BookingApiService>;
    authService = TestBed.inject(AuthService) as jasmine.SpyObj<AuthService>;
    store = TestBed.inject(BookingStore);
    store.selectedBranch.set(mockBranch);
    store.selectedOfficer.set(mockOfficer);
    store.productCategory.set('HOME');

    fixture = TestBed.createComponent(BookingDetailsStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load available slots from selected officer', () => {
    expect(component['availableSlots']()).toEqual(mockOfficer.availableSlots);
  });

  it('should validate required fields', () => {
    const form = component.bookingForm;

    expect(form.controls.slotStart.invalid).toBe(true);
    expect(form.controls.mode.invalid).toBe(true);

    form.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    expect(form.valid).toBe(true);
  });

  it('should create booking successfully', () => {
    bookingApiService.createBooking.and.returnValue(of(mockBooking));
    spyOn(store, 'next');

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
      topic: 'Test topic',
    });

    component.createBooking();

    expect(bookingApiService.createBooking).toHaveBeenCalledWith({
      profileId: 'prof-123',
      officerId: 'OFF-101',
      mode: 'VIDEO',
      slotStart: '2026-12-10T10:00:00Z',
      topic: 'Test topic',
    });
    expect(store.booking()).toEqual(mockBooking);
    expect(store.next).toHaveBeenCalled();
  });

  it('should create booking without optional topic', () => {
    bookingApiService.createBooking.and.returnValue(of(mockBooking));

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(bookingApiService.createBooking).toHaveBeenCalledWith({
      profileId: 'prof-123',
      officerId: 'OFF-101',
      mode: 'VIDEO',
      slotStart: '2026-12-10T10:00:00Z',
    });
  });

  it('should handle 409 SLOT_UNAVAILABLE error', () => {
    const error = {
      status: 409,
      error: { code: 'SLOT_UNAVAILABLE', message: 'Slot is booked' },
    };
    bookingApiService.createBooking.and.returnValue(throwError(() => error));

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(component['errorMessage']()).toContain('no longer available');
  });

  it('should handle 400 BAD_REQUEST error', () => {
    const error = {
      status: 400,
      error: { message: 'Invalid request' },
    };
    bookingApiService.createBooking.and.returnValue(throwError(() => error));

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(component['errorMessage']()).toBe('Invalid request');
  });

  it('should handle 401 UNAUTHORIZED error', () => {
    const error = { status: 401 };
    bookingApiService.createBooking.and.returnValue(throwError(() => error));

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(component['errorMessage']()).toContain('Unauthorized');
  });

  it('should not create booking without session', () => {
    Object.defineProperty(authService, 'session', { value: jasmine.createSpy().and.returnValue(null) });

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(bookingApiService.createBooking).not.toHaveBeenCalled();
    expect(component['errorMessage']()).toContain('User session not found');
  });

  it('should not create booking with invalid form', () => {
    component.bookingForm.patchValue({ slotStart: '', mode: '' });
    component.createBooking();

    expect(bookingApiService.createBooking).not.toHaveBeenCalled();
    expect(component.bookingForm.controls.slotStart.touched).toBe(true);
  });

  it('should refresh slots on error', () => {
    bookingApiService.listOfficers.and.returnValue(
      of([{ ...mockOfficer, availableSlots: ['2026-12-11T10:00:00Z'] }])
    );

    component.refreshSlots();

    expect(bookingApiService.listOfficers).toHaveBeenCalledWith({
      productCategory: 'HOME',
      branchId: 'BR-001',
    });
    expect(component['availableSlots']()).toEqual(['2026-12-11T10:00:00Z']);
  });

  it('should handle refresh slots error', () => {
    bookingApiService.listOfficers.and.returnValue(throwError(() => ({ status: 500 })));

    component.refreshSlots();

    expect(component['errorMessage']()).toBe('Failed to refresh slots. Please try again.');
  });

  it('should format slot timestamp', () => {
    const formatted = component.formatSlot('2026-12-10T10:00:00Z');
    expect(formatted).toContain('Dec');
    expect(formatted).toContain('10');
  });

  it('should handle invalid slot format', () => {
    const formatted = component.formatSlot('invalid-date');
    expect(formatted).toBe('Invalid Date');
  });

  it('should store booking ID in session storage', () => {
    spyOn(sessionStorage, 'setItem');
    bookingApiService.createBooking.and.returnValue(of(mockBooking));

    component.bookingForm.patchValue({
      slotStart: '2026-12-10T10:00:00Z',
      mode: 'VIDEO',
    });

    component.createBooking();

    expect(sessionStorage.setItem).toHaveBeenCalledWith('bankpilot.lastBookingId', 'booking-123');
  });

  it('should validate topic max length', () => {
    const topicControl = component.bookingForm.controls.topic;
    const longTopic = 'a'.repeat(256);

    topicControl.setValue(longTopic);
    expect(topicControl.invalid).toBe(true);

    topicControl.setValue('a'.repeat(255));
    expect(topicControl.valid).toBe(true);
  });
});

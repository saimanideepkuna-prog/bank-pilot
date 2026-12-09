import { TestBed } from '@angular/core/testing';

import { BookingStore } from './booking.store';
import { Branch, Officer, Booking } from '../../core/booking/booking.models';

describe('BookingStore', () => {
  let store: BookingStore;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [BookingStore],
    });
    store = TestBed.inject(BookingStore);
  });

  it('should start at step 1', () => {
    expect(store.currentStep()).toBe(1);
    expect(store.reachableStep()).toBe(1);
  });

  it('should allow step 2 after branch is selected', () => {
    const branch: Branch = {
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
    };

    store.selectedBranch.set(branch);
    expect(store.reachableStep()).toBe(2);
    expect(store.isComplete(1)).toBe(true);
    expect(store.canOpen(2)).toBe(true);
  });

  it('should allow step 3 after officer is selected', () => {
    const branch: Branch = {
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
    };

    const officer: Officer = {
      officerId: 'OFF-101',
      name: 'Test Officer',
      role: 'LOAN_OFFICER',
      specializations: ['HOME', 'PERSONAL'],
      branchId: 'BR-001',
      branchName: 'Test Branch',
      email: 'test@example.com',
      phone: '+918012345678',
      availableSlots: ['2026-12-10T10:00:00Z'],
    };

    store.selectedBranch.set(branch);
    store.selectedOfficer.set(officer);
    expect(store.reachableStep()).toBe(3);
    expect(store.isComplete(2)).toBe(true);
    expect(store.canOpen(3)).toBe(true);
  });

  it('should allow step 4 after booking is created', () => {
    const booking: Booking = {
      bookingId: '123',
      profileId: 'prof-123',
      officerId: 'OFF-101',
      applicationId: null,
      mode: 'VIDEO',
      slotStart: '2026-12-10T10:00:00Z',
      status: 'CONFIRMED',
      meetingLink: 'https://meet.example.com/123',
      branchId: null,
    };

    store.booking.set(booking);
    expect(store.reachableStep()).toBe(4);
    expect(store.isComplete(3)).toBe(true);
    expect(store.canOpen(4)).toBe(true);
  });

  it('should navigate forward with next()', () => {
    const branch: Branch = {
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
    };

    store.selectedBranch.set(branch);
    store.next();
    expect(store.currentStep()).toBe(2);
  });

  it('should navigate backward with back()', () => {
    store.currentStep.set(2);
    store.back();
    expect(store.currentStep()).toBe(1);
  });

  it('should not go below step 1 when calling back()', () => {
    store.currentStep.set(1);
    store.back();
    expect(store.currentStep()).toBe(1);
  });

  it('should not go above step 4 when calling next()', () => {
    store.currentStep.set(4);
    store.next();
    expect(store.currentStep()).toBe(4);
  });

  it('should reset all state', () => {
    const branch: Branch = {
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
    };

    store.selectedBranch.set(branch);
    store.productCategory.set('HOME');
    store.currentStep.set(2);

    store.reset();

    expect(store.currentStep()).toBe(1);
    expect(store.selectedBranch()).toBeNull();
    expect(store.selectedOfficer()).toBeNull();
    expect(store.productCategory()).toBeNull();
    expect(store.booking()).toBeNull();
  });

  it('should not allow navigation to unreachable steps', () => {
    store.goTo(3);
    expect(store.currentStep()).toBe(1);

    const branch: Branch = {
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
    };

    store.selectedBranch.set(branch);
    store.goTo(2);
    expect(store.currentStep()).toBe(2);

    store.goTo(4);
    expect(store.currentStep()).toBe(2);
  });
});

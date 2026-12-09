import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';

import { API_BASE_URL } from '../auth/api-base-url';
import { BookingApiService } from './booking-api.service';
import { Branch, Booking, Officer, Feedback } from './booking.models';

describe('BookingApiService', () => {
  let service: BookingApiService;
  let httpMock: HttpTestingController;
  const testBaseUrl = 'http://test-api';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        BookingApiService,
        { provide: API_BASE_URL, useValue: testBaseUrl },
      ],
    });
    service = TestBed.inject(BookingApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('listBranches', () => {
    it('should call GET /branches with pinCode', () => {
      const mockBranches: Branch[] = [
        {
          branchId: 'BR-001',
          name: 'BankPilot MG Road Branch',
          locationType: 'BRANCH',
          address: '12 MG Road, Bengaluru',
          pinCode: '560001',
          latitude: 12.9756,
          longitude: 77.605,
          distanceKm: 2.4,
          workingHours: 'Mon-Sat 10:00-16:00',
          services: ['Home Loans', 'Personal Loans'],
        },
      ];

      service.listBranches({ pinCode: '560001' }).subscribe((branches) => {
        expect(branches).toEqual(mockBranches);
      });

      const req = httpMock.expectOne((request) => {
        return request.url === `${testBaseUrl}/branches` && request.params.get('pinCode') === '560001';
      });
      expect(req.request.method).toBe('GET');
      req.flush(mockBranches);
    });

    it('should call GET /branches with latitude and longitude', () => {
      const mockBranches: Branch[] = [];

      service.listBranches({ latitude: 12.9756, longitude: 77.605 }).subscribe((branches) => {
        expect(branches).toEqual(mockBranches);
      });

      const req = httpMock.expectOne((request) => {
        return (
          request.url === `${testBaseUrl}/branches` &&
          request.params.get('latitude') === '12.9756' &&
          request.params.get('longitude') === '77.605'
        );
      });
      expect(req.request.method).toBe('GET');
      req.flush(mockBranches);
    });

    it('should include radiusKm and locationType when provided', () => {
      service.listBranches({ pinCode: '560001', radiusKm: 5, locationType: 'BRANCH' }).subscribe();

      const req = httpMock.expectOne((request) => {
        return (
          request.url === `${testBaseUrl}/branches` &&
          request.params.get('pinCode') === '560001' &&
          request.params.get('radiusKm') === '5' &&
          request.params.get('locationType') === 'BRANCH'
        );
      });
      expect(req.request.method).toBe('GET');
      req.flush([]);
    });
  });

  describe('listOfficers', () => {
    it('should call GET /officers with productCategory and branchId', () => {
      const mockOfficers: Officer[] = [
        {
          officerId: 'OFF-101',
          name: 'Rahul Mehta',
          role: 'LOAN_OFFICER',
          specializations: ['HOME', 'PERSONAL'],
          branchId: 'BR-001',
          branchName: 'BankPilot MG Road Branch',
          email: 'rahul.mehta@bankpilot.example.com',
          phone: '+918012345678',
          availableSlots: ['2026-12-10T10:00:00Z', '2026-12-10T11:00:00Z'],
        },
      ];

      service.listOfficers({ productCategory: 'HOME', branchId: 'BR-001' }).subscribe((officers) => {
        expect(officers).toEqual(mockOfficers);
      });

      const req = httpMock.expectOne((request) => {
        return (
          request.url === `${testBaseUrl}/officers` &&
          request.params.get('productCategory') === 'HOME' &&
          request.params.get('branchId') === 'BR-001'
        );
      });
      expect(req.request.method).toBe('GET');
      req.flush(mockOfficers);
    });

    it('should call GET /officers without filters', () => {
      service.listOfficers({}).subscribe();

      const req = httpMock.expectOne(`${testBaseUrl}/officers`);
      expect(req.request.method).toBe('GET');
      req.flush([]);
    });
  });

  describe('createBooking', () => {
    it('should call POST /bookings and return booking', () => {
      const request = {
        profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
        officerId: 'OFF-101',
        mode: 'VIDEO' as const,
        slotStart: '2026-12-10T10:00:00Z',
        topic: 'Home loan restructuring',
      };

      const mockBooking: Booking = {
        bookingId: '5e7f8a9b-0c1d-4e2f-9a3b-4c5d6e7f8a9b',
        profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
        officerId: 'OFF-101',
        applicationId: null,
        mode: 'VIDEO',
        slotStart: '2026-12-10T10:00:00Z',
        status: 'CONFIRMED',
        meetingLink: 'https://meet.bankpilot.example.com/abc-defg-hij',
        branchId: null,
        topic: 'Home loan restructuring',
      };

      service.createBooking(request).subscribe((booking) => {
        expect(booking).toEqual(mockBooking);
        expect(booking.meetingLink).toBeTruthy();
        expect(booking.status).toBe('CONFIRMED');
      });

      const req = httpMock.expectOne(`${testBaseUrl}/bookings`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(mockBooking);
    });

    it('should handle 409 SLOT_UNAVAILABLE error', () => {
      const request = {
        profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
        officerId: 'OFF-101',
        mode: 'VIDEO' as const,
        slotStart: '2026-12-10T10:00:00Z',
      };

      service.createBooking(request).subscribe({
        next: () => fail('should have failed with 409'),
        error: (error) => {
          expect(error.status).toBe(409);
          expect(error.error.code).toBe('SLOT_UNAVAILABLE');
        },
      });

      const req = httpMock.expectOne(`${testBaseUrl}/bookings`);
      req.flush({ code: 'SLOT_UNAVAILABLE', message: 'Selected slot is already booked' }, { status: 409, statusText: 'Conflict' });
    });

    it('should handle 400 BAD_REQUEST error', () => {
      const request = {
        profileId: '',
        officerId: 'OFF-101',
        mode: 'VIDEO' as const,
        slotStart: '2026-12-10T10:00:00Z',
      };

      service.createBooking(request).subscribe({
        next: () => fail('should have failed with 400'),
        error: (error) => {
          expect(error.status).toBe(400);
        },
      });

      const req = httpMock.expectOne(`${testBaseUrl}/bookings`);
      req.flush({ code: 'BAD_REQUEST', message: 'Invalid request' }, { status: 400, statusText: 'Bad Request' });
    });
  });

  describe('submitFeedback', () => {
    it('should call POST /feedback and return feedback', () => {
      const request = {
        profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
        targetType: 'CONSULTATION' as const,
        targetId: '5e7f8a9b-0c1d-4e2f-9a3b-4c5d6e7f8a9b',
        rating: 5,
        comment: 'Officer was very helpful.',
      };

      const mockFeedback: Feedback = {
        feedbackId: 'fb-123',
        profileId: '3fa85f64-5717-4562-b3fc-2c963f66afa6',
        targetType: 'CONSULTATION',
        targetId: '5e7f8a9b-0c1d-4e2f-9a3b-4c5d6e7f8a9b',
        rating: 5,
        comment: 'Officer was very helpful.',
        createdAt: '2026-12-10T10:00:00Z',
      };

      service.submitFeedback(request).subscribe((feedback) => {
        expect(feedback).toEqual(mockFeedback);
      });

      const req = httpMock.expectOne(`${testBaseUrl}/feedback`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(mockFeedback);
    });
  });
});

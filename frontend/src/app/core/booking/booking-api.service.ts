import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../auth/api-base-url';
import {
  Booking,
  Branch,
  CreateBookingRequest,
  CreateFeedbackRequest,
  Feedback,
  LocationType,
  Officer,
  ProductCategory,
} from './booking.models';

/** Calls the Officer Booking API. The x-api-key header is added by apiKeyInterceptor. */
@Injectable({ providedIn: 'root' })
export class BookingApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  /**
   * Calls GET /branches.
   * Provide either pinCode, or latitude and longitude.
   * Returns branches sorted by distance.
   */
  listBranches(params: {
    pinCode?: string;
    latitude?: number;
    longitude?: number;
    radiusKm?: number;
    locationType?: LocationType;
  }): Observable<Branch[]> {
    let httpParams = new HttpParams();
    if (params.pinCode) {
      httpParams = httpParams.set('pinCode', params.pinCode);
    }
    if (params.latitude !== undefined) {
      httpParams = httpParams.set('latitude', params.latitude.toString());
    }
    if (params.longitude !== undefined) {
      httpParams = httpParams.set('longitude', params.longitude.toString());
    }
    if (params.radiusKm !== undefined) {
      httpParams = httpParams.set('radiusKm', params.radiusKm.toString());
    }
    if (params.locationType) {
      httpParams = httpParams.set('locationType', params.locationType);
    }
    return this.http.get<Branch[]>(`${this.baseUrl}/branches`, { params: httpParams });
  }

  /**
   * Calls GET /officers.
   * Filter by product category and/or branch. Includes contact details and available slots.
   */
  listOfficers(params: { productCategory?: ProductCategory; branchId?: string }): Observable<Officer[]> {
    let httpParams = new HttpParams();
    if (params.productCategory) {
      httpParams = httpParams.set('productCategory', params.productCategory);
    }
    if (params.branchId) {
      httpParams = httpParams.set('branchId', params.branchId);
    }
    return this.http.get<Officer[]>(`${this.baseUrl}/officers`, { params: httpParams });
  }

  /**
   * Calls POST /bookings.
   * Book a video consultation or branch visit. Returns 409 if the slot is no longer available.
   */
  createBooking(request: CreateBookingRequest): Observable<Booking> {
    return this.http.post<Booking>(`${this.baseUrl}/bookings`, request);
  }

  /**
   * Calls POST /feedback.
   * Rate AI guidance or an officer consultation.
   */
  submitFeedback(request: CreateFeedbackRequest): Observable<Feedback> {
    return this.http.post<Feedback>(`${this.baseUrl}/feedback`, request);
  }
}

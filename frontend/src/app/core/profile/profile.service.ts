import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../auth/api-base-url';
import { AppNotification, LinkedProduct, Profile } from './profile.models';

/** Calls the customer profile and notification endpoints. The x-api-key header is added by the interceptor. */
@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  getProfile(profileId: string): Observable<Profile> {
    return this.http.get<Profile>(`${this.apiBaseUrl}/profiles/${profileId}`);
  }

  listLinkedProducts(profileId: string): Observable<LinkedProduct[]> {
    return this.http.get<LinkedProduct[]>(`${this.apiBaseUrl}/profiles/${profileId}/linked-products`);
  }

  listNotifications(profileId: string): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${this.apiBaseUrl}/profiles/${profileId}/notifications`);
  }

  markNotificationRead(notificationId: string): Observable<AppNotification> {
    return this.http.put<AppNotification>(`${this.apiBaseUrl}/notifications/${notificationId}/read`, {});
  }
}

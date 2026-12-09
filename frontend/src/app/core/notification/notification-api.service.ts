import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../auth/api-base-url';
import { AppNotification, NotificationFilter, PriorityResult, SetPriorityRequest } from './notification.models';

/** Calls the Notifications and Status APIs. The x-api-key header is added by apiKeyInterceptor. */
@Injectable({ providedIn: 'root' })
export class NotificationApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  listNotifications(profileId: string, filter: NotificationFilter = {}): Observable<AppNotification[]> {
    let params = new HttpParams();
    if (filter.unreadOnly) {
      params = params.set('unreadOnly', 'true');
    }
    if (filter.type) {
      params = params.set('type', filter.type);
    }
    return this.http.get<AppNotification[]>(`${this.baseUrl}/profiles/${profileId}/notifications`, { params });
  }

  markRead(notificationId: string): Observable<AppNotification> {
    return this.http.put<AppNotification>(`${this.baseUrl}/notifications/${notificationId}/read`, {});
  }

  setPriority(applicationId: string, request: SetPriorityRequest): Observable<PriorityResult> {
    return this.http.put<PriorityResult>(`${this.baseUrl}/loan-applications/${applicationId}/priority`, request);
  }
}

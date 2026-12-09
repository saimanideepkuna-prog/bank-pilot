import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../auth/api-base-url';
import {
  AnalyzeNeedRequest,
  ApplicationStatus,
  CreateLoanApplicationRequest,
  DocumentType,
  LoanApplication,
  LoanDocument,
  NeedAnalysis,
  Notification,
  Profile,
} from './loan.models';

/** Calls the Profile, Loan Application and Status APIs. The x-api-key header is added by apiKeyInterceptor. */
@Injectable({ providedIn: 'root' })
export class LoanApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  getProfile(profileId: string): Observable<Profile> {
    return this.http.get<Profile>(`${this.baseUrl}/profiles/${profileId}`);
  }

  analyzeNeed(request: AnalyzeNeedRequest): Observable<NeedAnalysis> {
    return this.http.post<NeedAnalysis>(`${this.baseUrl}/loan-needs/analyze`, request);
  }

  createApplication(request: CreateLoanApplicationRequest): Observable<LoanApplication> {
    return this.http.post<LoanApplication>(`${this.baseUrl}/loan-applications`, request);
  }

  uploadDocument(applicationId: string, documentType: DocumentType, file: File): Observable<LoanDocument> {
    const body = new FormData();
    body.append('documentType', documentType);
    body.append('file', file, file.name);
    return this.http.post<LoanDocument>(`${this.baseUrl}/loan-applications/${applicationId}/documents`, body);
  }

  getStatus(applicationId: string): Observable<ApplicationStatus> {
    return this.http.get<ApplicationStatus>(`${this.baseUrl}/loan-applications/${applicationId}/status`);
  }

  /**
   * Calls GET /profiles/{profileId}/notifications.
   * Returns list of notifications for the customer, newest first.
   */
  getNotifications(profileId: string, unreadOnly = false): Observable<Notification[]> {
    const options = unreadOnly ? { params: { unreadOnly: 'true' } } : {};
    return this.http.get<Notification[]>(`${this.baseUrl}/profiles/${profileId}/notifications`, options);
  }

  /**
   * Calls PUT /notifications/{notificationId}/read.
   * Marks a notification as read.
   */
  markNotificationRead(notificationId: string): Observable<Notification> {
    return this.http.put<Notification>(`${this.baseUrl}/notifications/${notificationId}/read`, {});
  }

  /**
   * Calls POST /loan-applications/{applicationId}/submit.
   * Submits a DRAFT application for bank review. Returns 409 if documents are missing or the application is not in DRAFT status.
   */
  submitApplication(applicationId: string): Observable<LoanApplication> {
    return this.http.post<LoanApplication>(`${this.baseUrl}/loan-applications/${applicationId}/submit`, {});
  }
}

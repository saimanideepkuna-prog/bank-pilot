import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';

export type AssistantRole = 'USER' | 'ASSISTANT';

export interface AssistantTurn {
  role: AssistantRole;
  content: string;
}

export interface AssistantReply {
  reply: string;
  model: string;
}

export interface LoanProduct {
  productId: string;
  name: string;
  category: string;
  requiredDocuments: string[];
}

export interface NeedAnalysis {
  suggestedCategory: string | null;
  suggestedProduct: LoanProduct | null;
  requiredDocuments: string[];
  eligibility: string;
  estimatedOffer: { [key: string]: unknown } | null;
  reasons: string[];
}

export interface LoanApplication {
  applicationId: string;
  productId: string;
  requestedAmount: number;
  status: string;
  requiredDocuments: string[];
}

export interface LoanOfficer {
  officerId: string;
  name: string;
  role: string;
  specializations: string[];
  branchId: string;
  branchName: string;
  availableSlots: string[];
}

export interface LoanBooking {
  bookingId: string;
  officerId: string;
  mode: 'VIDEO' | 'BRANCH_VISIT';
  slotStart: string;
  status: string;
  meetingLink: string | null;
  branchId: string | null;
}

@Injectable({ providedIn: 'root' })
export class LoanAssistantApiService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  chat(message: string, history: AssistantTurn[]): Observable<AssistantReply> {
    return this.http.post<AssistantReply>(
      `${this.apiBaseUrl}/loan-assistant/chat`,
      { message, history, groqConsent: true },
      { headers: this.authHeaders() },
    );
  }

  analyzeNeed(profileId: string, description: string, monthlyIncome: number, requestedAmount: number):
    Observable<NeedAnalysis> {
    return this.http.post<NeedAnalysis>(
      `${this.apiBaseUrl}/loan-needs/analyze`,
      { profileId, description, monthlyIncome, requestedAmount },
      { headers: this.authHeaders() },
    );
  }

  createApplication(profileId: string, productId: string, requestedAmount: number, tenureMonths: number,
    purpose: string): Observable<LoanApplication> {
    return this.http.post<LoanApplication>(
      `${this.apiBaseUrl}/loan-applications`,
      { profileId, productId, requestedAmount, tenureMonths, purpose },
      { headers: this.authHeaders() },
    );
  }

  listOfficers(): Observable<LoanOfficer[]> {
    return this.http.get<LoanOfficer[]>(`${this.apiBaseUrl}/officers`, { headers: this.authHeaders() });
  }

  createBooking(profileId: string, officerId: string, mode: LoanBooking['mode'], slotStart: string,
    topic: string): Observable<LoanBooking> {
    return this.http.post<LoanBooking>(
      `${this.apiBaseUrl}/bookings`,
      { profileId, officerId, mode, slotStart, topic },
      { headers: this.authHeaders() },
    );
  }

  private authHeaders(): HttpHeaders {
    const apiKey = this.auth.session()?.apiKey;
    if (!apiKey) {
      throw new Error('An authenticated BankPilot session is required.');
    }
    return new HttpHeaders({ 'x-api-key': apiKey });
  }
}

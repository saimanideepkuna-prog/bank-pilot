import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';

import { API_BASE_URL } from './api-base-url';
import { AuthSession, LoginRequest, SignUpRequest } from './auth.models';

export const SESSION_STORAGE_KEY = 'bankpilot.session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  private readonly sessionState = signal<AuthSession | null>(readStoredSession());

  readonly session = this.sessionState.asReadonly();
  readonly isAuthenticated = computed(() => this.sessionState() !== null);

  /**
   * Calls POST /auth/login. The session is NOT stored yet: the user must pass the MFA step first.
   * Call startSession() after MFA succeeds.
   */
  login(request: LoginRequest): Observable<AuthSession> {
    return this.http.post<AuthSession>(`${this.apiBaseUrl}/auth/login`, request);
  }

  /** Stores a session (and its API key) for this browser tab. Called after MFA succeeds. */
  startSession(session: AuthSession): void {
    this.storeSession(session);
  }

  /** Calls POST /auth/signup. Like login, the session is stored only after the MFA step. */
  signUp(request: SignUpRequest): Observable<AuthSession> {
    return this.http.post<AuthSession>(`${this.apiBaseUrl}/auth/signup`, request);
  }

  logout(): void {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    this.sessionState.set(null);
  }

  private storeSession(session: AuthSession): void {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    this.sessionState.set(session);
  }
}

function readStoredSession(): AuthSession | null {
  try {
    const raw = sessionStorage.getItem(SESSION_STORAGE_KEY);
    return raw ? (JSON.parse(raw) as AuthSession) : null;
  } catch {
    return null;
  }
}

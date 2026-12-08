import { InjectionToken } from '@angular/core';

/**
 * Base URL of the Loan360 AI REST API.
 * Defaults to the dev-server proxy path (see proxy.conf.json), which forwards to the backend on :8080.
 */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => '/api/v1',
});

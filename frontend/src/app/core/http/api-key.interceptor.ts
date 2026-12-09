import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { API_BASE_URL } from '../auth/api-base-url';
import { AuthService } from '../auth/auth.service';

/** Adds the x-api-key header to every BankPilot API call made after sign-in. */
export const apiKeyInterceptor: HttpInterceptorFn = (req, next) => {
  const apiBaseUrl = inject(API_BASE_URL);
  const apiKey = inject(AuthService).session()?.apiKey;
  if (!apiKey || !req.url.startsWith(apiBaseUrl)) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'x-api-key': apiKey } }));
};

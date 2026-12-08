import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';

import { API_BASE_URL } from './api-base-url';
import { AuthService } from './auth.service';

const PUBLIC_PATHS = ['/auth/signup', '/auth/login'];

/**
 * Sends the stored API key as x-api-key on every API call except sign-up and login.
 * A 401 on any other call means the key is missing or no longer valid, so the session is ended.
 */
export const apiKeyInterceptor: HttpInterceptorFn = (req, next) => {
  const baseUrl = inject(API_BASE_URL);
  const auth = inject(AuthService);
  const router = inject(Router);

  const isApiCall = req.url.startsWith(baseUrl);
  const isPublic = PUBLIC_PATHS.some((path) => req.url === `${baseUrl}${path}`);
  if (!isApiCall || isPublic) {
    return next(req);
  }

  const apiKey = auth.session()?.apiKey;
  const request = apiKey ? req.clone({ setHeaders: { 'x-api-key': apiKey } }) : req;

  return next(request).pipe(
    tap({
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 401) {
          auth.logout();
          router.navigateByUrl('/login');
        }
      },
    }),
  );
};

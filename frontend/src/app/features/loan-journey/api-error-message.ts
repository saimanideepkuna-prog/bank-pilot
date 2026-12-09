import { HttpErrorResponse } from '@angular/common/http';

import { ApiErrorBody } from '../../core/auth/auth.models';

/** Maps a failed API call to a message the user can act on. 401 is handled globally by apiKeyInterceptor. */
export function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'We could not reach the Loan360 AI server. Please try again shortly.';
    }
    if (error.status === 400 || error.status === 404 || error.status === 409) {
      const body = error.error as Partial<ApiErrorBody> | null;
      if (body?.message) {
        return body.message;
      }
    }
  }
  return fallback;
}

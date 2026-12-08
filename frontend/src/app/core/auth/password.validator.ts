import { AbstractControl, ValidationErrors } from '@angular/forms';

/** BCrypt only uses the first 72 bytes, so the backend rejects longer passwords. Mirror that rule here. */
export const BCRYPT_MAX_PASSWORD_BYTES = 72;

export function passwordWithinBcryptLimit(control: AbstractControl): ValidationErrors | null {
  const value: string = control.value ?? '';
  return new TextEncoder().encode(value).length <= BCRYPT_MAX_PASSWORD_BYTES
    ? null
    : { passwordTooLong: true };
}

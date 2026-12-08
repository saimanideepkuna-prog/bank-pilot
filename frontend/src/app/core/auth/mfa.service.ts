import { Injectable, signal } from '@angular/core';

/**
 * Demo-only MFA. Issues a one-time 6-digit code that the user must enter before a session starts.
 * Nothing is sent by SMS or email; the code is shown on screen (demoCode) so the flow can be tested.
 * Replace with a real OTP service when the backend supports it.
 */
@Injectable({ providedIn: 'root' })
export class MfaService {
  private code: string | null = null;

  /** The current code, displayed on the verification step. */
  readonly demoCode = signal<string | null>(null);

  /** Creates a new code, replacing any previous one. */
  issue(): string {
    const random = crypto.getRandomValues(new Uint32Array(1))[0];
    const code = String(100000 + (random % 900000));
    this.code = code;
    this.demoCode.set(code);
    return code;
  }

  /** Returns true once for the right code. A correct code is used up and cannot be reused. */
  verify(input: string): boolean {
    if (this.code !== null && input.trim() === this.code) {
      this.clear();
      return true;
    }
    return false;
  }

  clear(): void {
    this.code = null;
    this.demoCode.set(null);
  }
}

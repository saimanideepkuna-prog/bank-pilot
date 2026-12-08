import { FormControl } from '@angular/forms';

import { passwordWithinBcryptLimit } from './password.validator';

describe('passwordWithinBcryptLimit', () => {
  it('accepts a 72-byte password', () => {
    expect(passwordWithinBcryptLimit(new FormControl('a'.repeat(72)))).toBeNull();
  });

  it('rejects a password longer than 72 bytes', () => {
    expect(passwordWithinBcryptLimit(new FormControl('a'.repeat(73)))).toEqual({ passwordTooLong: true });
  });

  it('counts multi-byte UTF-8 characters by bytes, not characters', () => {
    // 37 two-byte characters = 74 bytes, although only 37 characters long.
    expect(passwordWithinBcryptLimit(new FormControl('é'.repeat(37)))).toEqual({ passwordTooLong: true });
  });

  it('leaves empty values to the required validator', () => {
    expect(passwordWithinBcryptLimit(new FormControl(''))).toBeNull();
  });
});

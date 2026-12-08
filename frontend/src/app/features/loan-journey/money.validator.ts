import { AbstractControl, ValidationErrors } from '@angular/forms';

/** Backend rule for amounts: positive, at most 13 integer digits and 2 decimals. Empty values pass (use required for mandatory). */
export function moneyValidator(control: AbstractControl): ValidationErrors | null {
  const value = control.value;
  if (value === null || value === undefined || value === '') {
    return null;
  }
  const text = String(value);
  if (!/^\d{1,13}(\.\d{1,2})?$/.test(text)) {
    return { money: true };
  }
  return Number(value) > 0 ? null : { positive: true };
}

/** Message for a money field, or null when the field is untouched or valid. */
export function moneyError(control: AbstractControl, label: string): string | null {
  if (!control.touched || !control.errors) return null;
  if (control.errors['required']) return `${label} is required.`;
  if (control.errors['positive']) return `${label} must be greater than zero.`;
  if (control.errors['money']) return `${label} must be a positive amount with at most 2 decimals.`;
  if (control.errors['min']) return `${label} must be at least ${control.errors['min'].min}.`;
  if (control.errors['max']) return `${label} must be at most ${control.errors['max'].max}.`;
  return null;
}

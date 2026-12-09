import { Pipe, PipeTransform } from '@angular/core';

export const RUPEE_PREFIX = 'Rs. ';

/** Formats an amount the Indian way: Rs. 1,00,000. */
export function formatRupees(value: number | string | null | undefined, maxFractionDigits = 0): string {
  const amount = Number(value);
  if (value === null || value === undefined || value === '' || Number.isNaN(amount)) {
    return '';
  }
  return RUPEE_PREFIX + amount.toLocaleString('en-IN', { maximumFractionDigits: maxFractionDigits });
}

@Pipe({ name: 'rupees', standalone: true })
export class RupeesPipe implements PipeTransform {
  transform(value: number | string | null | undefined, maxFractionDigits = 0): string {
    return formatRupees(value, maxFractionDigits);
  }
}

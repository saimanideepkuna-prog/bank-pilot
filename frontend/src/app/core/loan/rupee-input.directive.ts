import { Directive, ElementRef, HostListener, forwardRef, inject } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

import { RUPEE_PREFIX, formatRupees } from './rupees';

/** The backend accepts at most 13 integer digits for an amount. */
const MAX_DIGITS = 13;

/**
 * Text input for a whole-rupee amount. It shows "Rs. 1,00,000" (Indian grouping), accepts digits only and
 * gives the form a plain number (or null when empty).
 */
@Directive({
  selector: 'input[appRupeeInput]',
  standalone: true,
  host: { inputmode: 'numeric', autocomplete: 'off', placeholder: 'Rs. 1,00,000' },
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => RupeeInputDirective), multi: true }],
})
export class RupeeInputDirective implements ControlValueAccessor {
  private readonly input = inject<ElementRef<HTMLInputElement>>(ElementRef).nativeElement;
  private onChange: (value: number | null) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  writeValue(value: number | string | null): void {
    const digits = toDigits(value === null || value === undefined ? '' : String(Math.trunc(Number(value))));
    this.input.value = digits ? formatRupees(digits) : '';
  }

  registerOnChange(fn: (value: number | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(disabled: boolean): void {
    this.input.disabled = disabled;
  }

  /** Stops letters and symbols before they appear. Pasted text is cleaned in onInput. */
  @HostListener('beforeinput', ['$event'])
  onBeforeInput(event: InputEvent): void {
    if (event.data && /\D/.test(event.data) && event.inputType.startsWith('insert') && event.inputType !== 'insertFromPaste') {
      event.preventDefault();
    }
  }

  @HostListener('input')
  onInput(): void {
    const raw = this.input.value;
    const caret = this.input.selectionStart ?? raw.length;
    const digitsBeforeCaret = toDigits(raw.slice(0, caret)).length;

    const digits = toDigits(raw).slice(0, MAX_DIGITS);
    this.input.value = digits ? formatRupees(digits) : '';
    this.moveCaret(Math.min(digitsBeforeCaret, digits.length));
    this.onChange(digits ? Number(digits) : null);
  }

  @HostListener('blur')
  onBlur(): void {
    this.onTouched();
  }

  /** Puts the caret after the given number of digits, so typing in the middle of a number keeps its place. */
  private moveCaret(digitCount: number): void {
    const text = this.input.value;
    let position = text.length ? RUPEE_PREFIX.length : 0;
    let seen = 0;
    while (seen < digitCount && position < text.length) {
      if (/\d/.test(text[position])) seen++;
      position++;
    }
    this.input.setSelectionRange(position, position);
  }
}

/** Digits only, without leading zeros. */
function toDigits(text: string): string {
  return text.replace(/\D/g, '').replace(/^0+(?=\d)/, '');
}

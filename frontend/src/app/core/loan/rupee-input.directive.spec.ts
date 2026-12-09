import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';

import { RupeeInputDirective } from './rupee-input.directive';
import { formatRupees } from './rupees';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RupeeInputDirective],
  template: '<input type="text" appRupeeInput [formControl]="control" />',
})
class HostComponent {
  control = new FormControl<number | null>(null);
}

describe('formatRupees', () => {
  it('uses Indian digit grouping', () => {
    expect(formatRupees(100000)).toBe('Rs. 1,00,000');
    expect(formatRupees(800000)).toBe('Rs. 8,00,000');
    expect(formatRupees(2500000)).toBe('Rs. 25,00,000');
    expect(formatRupees(850)).toBe('Rs. 850');
  });

  it('returns an empty string for a missing value', () => {
    expect(formatRupees(null)).toBe('');
    expect(formatRupees('')).toBe('');
  });
});

describe('RupeeInputDirective', () => {
  let fixture: ComponentFixture<HostComponent>;
  let input: HTMLInputElement;
  let control: FormControl<number | null>;

  function type(text: string): void {
    input.value = text;
    input.setSelectionRange(text.length, text.length);
    input.dispatchEvent(new Event('input'));
  }

  beforeEach(() => {
    fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    input = fixture.nativeElement.querySelector('input');
    control = fixture.componentInstance.control;
  });

  it('shows a model value formatted as rupees', () => {
    control.setValue(100000);
    expect(input.value).toBe('Rs. 1,00,000');
  });

  it('formats typed digits and gives the form a plain number', () => {
    type('100000');
    expect(input.value).toBe('Rs. 1,00,000');
    expect(control.value).toBe(100000);
  });

  it('drops everything that is not a digit, including pasted text', () => {
    type('Rs. 8,5a0.00x');
    expect(input.value).toBe('Rs. 85,000');
    expect(control.value).toBe(85000);
  });

  it('clears the form value when the field is emptied', () => {
    type('5000');
    type('');
    expect(input.value).toBe('');
    expect(control.value).toBeNull();
  });

  it('limits the amount to 13 digits and strips leading zeros', () => {
    type('00012345678901234');
    expect(control.value).toBe(1234567890123);
    expect(input.value).toBe('Rs. 12,34,56,78,90,123');
  });

  it('blocks letters and symbols as they are typed', () => {
    const event = new InputEvent('beforeinput', { data: 'a', inputType: 'insertText', cancelable: true });
    input.dispatchEvent(event);
    expect(event.defaultPrevented).toBeTrue();

    const digit = new InputEvent('beforeinput', { data: '7', inputType: 'insertText', cancelable: true });
    input.dispatchEvent(digit);
    expect(digit.defaultPrevented).toBeFalse();
  });
});

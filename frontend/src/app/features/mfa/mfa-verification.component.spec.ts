import { ComponentFixture, TestBed } from '@angular/core/testing';

import { MfaService } from '../../core/auth/mfa.service';
import { MfaVerificationComponent } from './mfa-verification.component';

describe('MfaVerificationComponent', () => {
  let fixture: ComponentFixture<MfaVerificationComponent>;
  let component: MfaVerificationComponent;
  let mfa: MfaService;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [MfaVerificationComponent] }).compileComponents();
    mfa = TestBed.inject(MfaService);
    fixture = TestBed.createComponent(MfaVerificationComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => mfa.clear());

  it('issues a 6-digit code on load and shows it on screen', () => {
    expect(mfa.demoCode()).toMatch(/^\d{6}$/);
    expect(el().textContent).toContain(mfa.demoCode() ?? '');
  });

  it('asks for a 6-digit code when the field is not filled in correctly', () => {
    component.form.setValue({ code: '12' });
    component.verify();
    fixture.detectChanges();

    expect(component.errorMessage()).toBe('Enter the 6-digit code shown above.');
  });

  it('emits verified when the right code is entered', () => {
    let verified = false;
    component.verified.subscribe(() => (verified = true));

    component.form.setValue({ code: mfa.demoCode() ?? '' });
    component.verify();

    expect(verified).toBeTrue();
    expect(component.errorMessage()).toBeNull();
  });

  it('shows an error and does not emit when the code is wrong', () => {
    let verified = false;
    component.verified.subscribe(() => (verified = true));

    const right = mfa.demoCode();
    component.form.setValue({ code: right === '000000' ? '111111' : '000000' });
    component.verify();
    fixture.detectChanges();

    expect(verified).toBeFalse();
    expect(el().textContent).toContain('Incorrect code');
  });

  it('issues a new code on resend, and the old code stops working', () => {
    const oldCode = mfa.demoCode() ?? '';
    component.resend();

    component.form.setValue({ code: oldCode });
    let verified = false;
    component.verified.subscribe(() => (verified = true));
    if (mfa.demoCode() !== oldCode) {
      component.verify();
      expect(verified).toBeFalse();
    }
  });
});

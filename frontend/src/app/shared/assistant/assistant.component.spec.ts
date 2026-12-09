import { ComponentFixture, TestBed } from '@angular/core/testing';

import { AssistantComponent, replyTo } from './assistant.component';

describe('replyTo', () => {
  it('greets the customer', () => {
    expect(replyTo('hello there')).toContain('Hello!');
  });

  it('explains required documents', () => {
    expect(replyTo('What documents do I need?')).toContain('salary slip');
  });

  it('explains eligibility without promising a rate', () => {
    expect(replyTo('Am I eligible for a loan?')).toContain('Eligibility depends');
  });

  it('explains how to track an application', () => {
    expect(replyTo('How do I track my application?')).toContain('Notifications and status');
  });

  it('explains urgent requests', () => {
    expect(replyTo('I need the money urgently')).toContain('urgent');
  });

  it('explains branch and officer booking is coming soon', () => {
    expect(replyTo('Can I book an officer?')).toContain('coming soon');
  });

  it('falls back to the list of topics for anything else', () => {
    expect(replyTo('xyz')).toContain('Try one of the quick questions');
  });
});

describe('AssistantComponent', () => {
  let fixture: ComponentFixture<AssistantComponent>;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const launcher = (): HTMLButtonElement => el().querySelector<HTMLButtonElement>('button.ai-launcher')!;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AssistantComponent] }).compileComponents();
    fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();
  });

  it('shows a launcher button in the page with an accessible label', () => {
    expect(launcher()).toBeTruthy();
    expect(launcher().textContent).toContain('Ask Loan360 AI');
    expect(launcher().getAttribute('aria-expanded')).toBe('false');
  });

  it('opens and closes the chat panel', () => {
    launcher().click();
    fixture.detectChanges();
    expect(el().querySelector('.ai-panel')).toBeTruthy();
    expect(launcher().getAttribute('aria-expanded')).toBe('true');

    el().querySelector<HTMLButtonElement>('button[aria-label="Close assistant"]')?.click();
    fixture.detectChanges();
    expect(el().querySelector('.ai-panel')).toBeNull();
  });

  it('starts with a welcome message from the assistant', () => {
    launcher().click();
    fixture.detectChanges();
    expect(el().textContent).toContain('Loan360 AI assistant');
    expect(el().querySelector('.ai-bubble.is-bot')).toBeTruthy();
  });

  it('answers a typed question', () => {
    launcher().click();
    fixture.detectChanges();
    fixture.componentInstance.draft.set('What documents do I need?');
    fixture.componentInstance.send();
    fixture.detectChanges();

    const user = el().querySelector('.ai-bubble.is-user');
    expect(user?.textContent).toContain('What documents do I need?');
    expect(el().textContent).toContain('salary slip');
    expect(fixture.componentInstance.draft()).toBe('');
  });

  it('ignores an empty question', () => {
    fixture.componentInstance.draft.set('   ');
    fixture.componentInstance.send();
    expect(fixture.componentInstance.messages().length).toBe(1);
  });

  it('answers a quick question chip', () => {
    launcher().click();
    fixture.detectChanges();
    const chip = el().querySelector<HTMLButtonElement>('.ai-chip');
    chip?.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.messages().length).toBe(3);
  });
});

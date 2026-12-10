import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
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
  let httpMock: HttpTestingController;

  const el = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const launcher = (): HTMLButtonElement => el().querySelector<HTMLButtonElement>('button.ai-launcher')!;
  const chatRequest = () => httpMock.expectOne((req) => req.url.endsWith('/api/v1/assistant/chat'));

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AssistantComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AssistantComponent);
    fixture.detectChanges();
  });

  afterEach(() => httpMock.verify());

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

  it('sends a typed question and shows the reply', () => {
    launcher().click();
    fixture.detectChanges();
    fixture.componentInstance.draft.set('What documents do I need?');
    fixture.componentInstance.send();
    fixture.detectChanges();

    const user = el().querySelector('.ai-bubble.is-user');
    expect(user?.textContent).toContain('What documents do I need?');
    expect(fixture.componentInstance.draft()).toBe('');

    chatRequest().flush({ reply: 'Upload your salary slip and bank statement.' });
    fixture.detectChanges();
    expect(el().textContent).toContain('Upload your salary slip');
  });

  it('renders a markdown table reply as plain readable items, without pipes or asterisks', () => {
    launcher().click();
    fixture.detectChanges();
    fixture.componentInstance.draft.set('What is the rate?');
    fixture.componentInstance.send();

    chatRequest().flush({
      reply: [
        '| Typical Personal-Loan Rate (approx.) | Notes |',
        '|---|---|',
        '| **10% – 12% per annum** | For borrowers with a strong credit score. |',
      ].join('\n'),
    });
    fixture.detectChanges();

    const bots = el().querySelectorAll('.ai-bubble.is-bot.ai-reply');
    const bot = bots[bots.length - 1];
    expect(bot).toBeTruthy();
    expect(bot?.querySelectorAll('li').length).toBe(1);
    expect(bot?.querySelector('li strong')?.textContent).toContain('10% – 12% per annum');
    expect(bot?.textContent).not.toContain('|');
    expect(bot?.textContent).not.toContain('**');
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
    chatRequest().flush({ reply: 'Done.' });
    expect(fixture.componentInstance.messages().length).toBe(3);
  });

  it('shows a friendly message when the assistant is unavailable', () => {
    launcher().click();
    fixture.detectChanges();
    fixture.componentInstance.draft.set('Hi');
    fixture.componentInstance.send();
    chatRequest().flush('error', { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();
    expect(el().textContent).toContain('temporarily unavailable');
  });
});

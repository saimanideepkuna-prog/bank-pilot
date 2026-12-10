import { Component, ElementRef, ViewChild, signal, inject } from '@angular/core';
import { AssistantApiService, ChatHistoryEntry } from '../../core/assistant/assistant-api.service';
import { formatReply } from './reply-format';

export interface ChatMessage {
  from: 'user' | 'bot';
  text: string;
}

const WELCOME =
  'Hi, I am the Loan360 AI assistant powered by GROQ. I can help with documents, eligibility, tracking your application and urgent requests.';

/** Quick questions shown above the input. */
export const SUGGESTIONS = [
  'What documents do I need?',
  'Am I eligible?',
  'How do I track my application?',
  'I need the money urgently',
] as const;

/**
 * Scripted answers. This is a demo assistant: it matches keywords and does not call an AI model yet.
 * Exported so the matching rules can be tested directly.
 */
export function replyTo(message: string): string {
  const text = message.toLowerCase();
  if (/\b(hi|hello|hey)\b/.test(text)) {
    return 'Hello! Ask me about documents, eligibility, tracking your application or urgent requests.';
  }
  if (/document|upload|payslip|salary slip|statement|id proof|address proof/.test(text)) {
    return 'Upload your salary slip, bank statement, ID proof and address proof on the application page. The status page marks each one as valid, needs review or invalid.';
  }
  if (/eligib|qualify|interest|rate|emi|how much/.test(text)) {
    return 'Eligibility depends on your income, existing EMIs and the product you choose. Use "Apply for a loan" to get a guided estimate. The bank confirms the final rate at approval.';
  }
  if (/track|status|progress|where is/.test(text)) {
    return 'Open "Notifications and status" and paste your application ID. You will see the current stage, pending items and each document\'s check result.';
  }
  if (/urgent|priority|emergency|deadline|asap/.test(text)) {
    return 'Flag the application as urgent on the "Notifications and status" page, with a reason and a future deadline. Alternatives such as a top-up or overdraft may be suggested.';
  }
  if (/officer|branch|book|appointment|visit/.test(text)) {
    return 'Booking a branch visit or officer call is coming soon. Until then, notifications will keep you updated on your application.';
  }
  return 'I can help with documents, eligibility, tracking your application and urgent requests. Try one of the quick questions below.';
}

/** Floating assistant in the bottom-right corner. Opens a chat panel with scripted answers. */
@Component({
  selector: 'app-assistant',
  standalone: true,
  imports: [],
  styles: [
    `
      .ai-launcher {
        align-items: center;
        background: var(--bp-primary);
        border: 3px solid var(--bp-accent);
        border-radius: 999px;
        bottom: 1.25rem;
        box-shadow: 0 10px 24px rgba(11, 61, 145, 0.35);
        color: #fff;
        display: inline-flex;
        gap: 0.5rem;
        padding: 0.6rem 1rem 0.6rem 0.75rem;
        position: fixed;
        right: 1.25rem;
        z-index: 1050;
      }
      .ai-launcher:hover,
      .ai-launcher:focus-visible {
        background: var(--bp-primary-dark);
      }
      .ai-panel {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 1rem;
        bottom: 5.5rem;
        box-shadow: 0 18px 40px rgba(11, 61, 145, 0.25);
        display: flex;
        flex-direction: column;
        height: min(540px, 70vh);
        max-height: calc(100vh - 7rem);
        position: fixed;
        right: 1.25rem;
        width: min(380px, calc(100vw - 2.5rem));
        z-index: 1050;
      }
      .ai-header {
        background: linear-gradient(135deg, var(--bp-primary) 0%, var(--bp-primary-dark) 100%);
        border-radius: 1rem 1rem 0 0;
        border-bottom: 3px solid var(--bp-accent);
        color: #fff;
        padding: 0.85rem 1rem;
      }
      .ai-header .ai-title {
        color: #fff;
        font-weight: 700;
      }
      .ai-header .ai-subtitle {
        color: rgba(255, 255, 255, 0.9);
        font-size: 0.78rem;
      }
      .ai-messages {
        background: var(--bp-page-bg);
        flex: 1 1 auto;
        min-height: 0;
        overflow-y: auto;
        padding: 0.9rem;
      }
      .ai-bubble {
        border-radius: 0.9rem;
        font-size: 0.92rem;
        line-height: 1.4;
        margin-bottom: 0.6rem;
        max-width: 85%;
        padding: 0.55rem 0.8rem;
      }
      .ai-bubble.is-bot {
        background: #fff;
        border: 1px solid var(--bp-border);
        color: var(--bp-text);
      }
      .ai-reply p {
        margin: 0 0 0.45rem;
      }
      .ai-reply p:last-child {
        margin-bottom: 0;
      }
      .ai-reply ul {
        margin: 0 0 0.45rem;
        padding-left: 1.1rem;
      }
      .ai-reply li {
        margin-bottom: 0.3rem;
      }
      .ai-bubble.is-user {
        background: var(--bp-primary);
        color: #fff;
        margin-left: auto;
        white-space: pre-wrap;
      }
      .ai-suggestions {
        border-top: 1px solid var(--bp-border);
        display: flex;
        flex: 0 0 auto;
        flex-wrap: nowrap;
        gap: 0.35rem;
        overflow-x: auto;
        padding: 0.45rem 0.75rem 0;
        scrollbar-width: thin;
      }
      .ai-chip {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 999px;
        color: var(--bp-primary-dark);
        flex: 0 0 auto;
        font-size: 0.72rem;
        line-height: 1.2;
        padding: 0.2rem 0.55rem;
        white-space: nowrap;
      }
      .ai-chip:hover {
        background: var(--bp-page-bg);
      }
      .ai-footer-note {
        color: var(--bp-muted);
        font-size: 0.72rem;
        padding: 0.4rem 0.9rem 0;
      }
      .ai-typing {
        animation: ai-pulse 1.4s ease-in-out infinite;
        display: inline-block;
      }
      @keyframes ai-pulse {
        0%, 100% { opacity: 0.3; }
        50% { opacity: 1; }
      }
      @media (max-width: 575.98px) {
        .ai-launcher {
          bottom: 1rem;
          right: 1rem;
        }
        .ai-panel {
          bottom: 4.75rem;
          height: 70vh;
          right: 0.75rem;
          width: calc(100vw - 1.5rem);
        }
      }
    `,
  ],
  template: `
    @if (open()) {
      <section class="ai-panel" role="dialog" aria-modal="false" aria-labelledby="ai-title">
        <header class="ai-header d-flex justify-content-between align-items-center">
          <div>
            <div id="ai-title" class="ai-title">Loan360 AI assistant</div>
            <div class="ai-subtitle">Powered by GROQ AI</div>
          </div>
          <button type="button" class="btn btn-sm btn-light" aria-label="Close assistant" (click)="toggle()">&times;</button>
        </header>

        <div #messagesBox class="ai-messages" aria-live="polite">
          @for (message of messages(); track $index) {
            @if (message.from === 'bot') {
              <div class="ai-bubble is-bot ai-reply">
                @for (block of formatReply(message.text); track $index) {
                  @if (block.kind === 'paragraph') {
                    <p>
                      @for (run of block.runs; track $index) {
                        @if (run.bold) {
                          <strong>{{ run.text }}</strong>
                        } @else {
                          <span>{{ run.text }}</span>
                        }
                      }
                    </p>
                  } @else {
                    <ul>
                      @for (item of block.items; track $index) {
                        <li>
                          @for (run of item; track $index) {
                            @if (run.bold) {
                              <strong>{{ run.text }}</strong>
                            } @else {
                              <span>{{ run.text }}</span>
                            }
                          }
                        </li>
                      }
                    </ul>
                  }
                }
              </div>
            } @else {
              <div class="ai-bubble is-user">{{ message.text }}</div>
            }
          }
          @if (loading()) {
            <div class="ai-bubble is-bot">
              <span class="ai-typing">●●●</span>
            </div>
          }
        </div>

        <div class="ai-suggestions">
          @for (suggestion of suggestions; track suggestion) {
            <button type="button" class="ai-chip" (click)="ask(suggestion)">{{ suggestion }}</button>
          }
        </div>

        <form class="d-flex gap-2 p-3 pb-2" (submit)="$event.preventDefault(); send()">
          <label class="visually-hidden" for="ai-input">Type your question</label>
          <input
            id="ai-input"
            class="form-control"
            autocomplete="off"
            placeholder="Type your question"
            [value]="draft()"
            (input)="draft.set($any($event.target).value)"
          />
          <button type="submit" class="btn btn-primary" [disabled]="!draft().trim() || loading()">Send</button>
        </form>
        <p class="ai-footer-note mb-2">Do not share passwords or account numbers here.</p>
      </section>
    }

    <button
      type="button"
      class="ai-launcher"
      [attr.aria-expanded]="open()"
      (click)="toggle()"
    >
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z"/></svg>
      <span>{{ open() ? 'Close' : 'Ask Loan360 AI' }}</span>
    </button>
  `,
})
export class AssistantComponent {
  private readonly assistantApi = inject(AssistantApiService);

  readonly suggestions = SUGGESTIONS;
  readonly open = signal(false);
  readonly draft = signal('');
  readonly messages = signal<ChatMessage[]>([{ from: 'bot', text: WELCOME }]);
  readonly loading = signal(false);
  readonly formatReply = formatReply;

  @ViewChild('messagesBox') private messagesBox?: ElementRef<HTMLElement>;

  toggle(): void {
    this.open.update((value) => !value);
  }

  ask(question: string): void {
    this.post(question);
  }

  send(): void {
    const text = this.draft().trim();
    if (!text) {
      return;
    }
    this.post(text);
    this.draft.set('');
  }

  private post(text: string): void {
    // Add user message
    this.messages.update((list) => [...list, { from: 'user', text }]);
    this.scrollToBottom();

    // Set loading state
    this.loading.set(true);

    // Build history for API (exclude system welcome message)
    const history: ChatHistoryEntry[] = this.messages()
      .slice(1) // Skip welcome message
      .map((msg) => ({
        role: msg.from === 'user' ? 'user' : 'assistant',
        content: msg.text,
      })) as ChatHistoryEntry[];

    // Call API
    this.assistantApi.chat({ message: text, history }).subscribe({
      next: (response) => {
        this.messages.update((list) => [...list, { from: 'bot', text: response.reply }]);
        this.loading.set(false);
        this.scrollToBottom();
      },
      error: (error) => {
        console.error('Assistant API error:', error);
        const errorMessage =
          'Sorry, I am temporarily unavailable. Please try again in a moment or use the quick questions below.';
        this.messages.update((list) => [...list, { from: 'bot', text: errorMessage }]);
        this.loading.set(false);
        this.scrollToBottom();
      },
    });
  }

  private scrollToBottom(): void {
    queueMicrotask(() => {
      const box = this.messagesBox?.nativeElement;
      if (box) {
        box.scrollTop = box.scrollHeight;
      }
    });
  }
}

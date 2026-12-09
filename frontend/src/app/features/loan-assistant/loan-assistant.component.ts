import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { AuthService } from '../../core/auth/auth.service';
import {
  AssistantTurn,
  LoanAssistantApiService,
  LoanBooking,
  LoanOfficer,
  NeedAnalysis,
} from './loan-assistant-api.service';

@Component({
  selector: 'app-loan-assistant',
  standalone: true,
  imports: [FormsModule, DatePipe],
  template: `
    <header class="bp-site-header py-3">
      <div class="container d-flex align-items-center justify-content-between">
        <a class="bp-brand" href="/home">BankPilot</a>
        <a class="btn btn-outline-secondary btn-sm" href="/home">Back to home</a>
      </div>
    </header>

    <main class="bp-main">
      <div class="container py-4">
        <div class="row justify-content-center">
          <div class="col-12 col-xl-10">
            <section class="card bp-card p-4 p-md-5" aria-labelledby="assistant-title">
              <h1 id="assistant-title" class="h3 fw-bold">Loan360 AI</h1>
              <p class="text-secondary">
                Ask about BankPilot loan products, application steps, or general financial literacy.
                Eligibility and EMI figures are estimates until confirmed by the bank.
              </p>

              <div class="alert alert-warning" role="note">
                Chat text is sent to Groq Cloud only after you consent and send a message. The server
                redacts common identifiers, but do not enter passwords, one-time codes, PAN, Aadhaar,
                account numbers, or document images. Redaction cannot guarantee removal of all personal data.
              </div>

              <label class="form-check mb-3">
                <input id="groq-consent" class="form-check-input" type="checkbox" [(ngModel)]="groqConsent" />
                <span class="form-check-label">
                  I agree to send my chat message and recent conversation to Groq Cloud for a response.
                </span>
              </label>

              <section class="border rounded p-3 mb-3" aria-label="Chat conversation" aria-live="polite">
                @if (messages().length === 0) {
                  <p class="text-secondary mb-0">
                    For example: “I want a ₹5 lakh personal loan for a kitchen renovation. What documents do I need?”
                  </p>
                }
                @for (turn of messages(); track $index) {
                  <p class="mb-2" [class.text-end]="turn.role === 'USER'">
                    <strong>{{ turn.role === 'USER' ? 'You' : 'Loan360 AI' }}:</strong> {{ turn.content }}
                  </p>
                }
                @if (chatError(); as error) {
                  <p class="text-danger mb-0" role="alert">{{ error }}</p>
                }
                @if (sending()) {
                  <p class="text-secondary mb-0" role="status">Loan360 AI is responding…</p>
                }
              </section>

              <form (ngSubmit)="sendMessage()" class="mb-4">
                <label for="chat-message" class="form-label">Your question</label>
                <textarea id="chat-message" name="message" class="form-control" rows="3"
                  [(ngModel)]="draftMessage" maxlength="2000" required
                  placeholder="Ask about a loan or application step"></textarea>
                <button class="btn btn-primary mt-2" type="submit"
                  [disabled]="!groqConsent || !draftMessage.trim() || sending()">
                  {{ sending() ? 'Sending…' : 'Send to Loan360 AI' }}
                </button>
              </form>

              <hr />
              <h2 class="h5 fw-bold">Check eligibility and apply</h2>
              <p class="text-secondary">
                This uses BankPilot’s eligibility estimate. Creating an application below saves a draft only;
                it does not submit an application or upload documents.
              </p>
              @if (!profileId) {
                <p class="text-warning" role="status">A customer profile is required for eligibility and bookings.</p>
              }
              <form (ngSubmit)="analyzeNeed()" class="row g-3">
                <div class="col-12">
                  <label for="loan-purpose" class="form-label">Loan purpose</label>
                  <input id="loan-purpose" name="purpose" class="form-control" [(ngModel)]="purpose"
                    maxlength="2000" required />
                </div>
                <div class="col-12 col-md-6">
                  <label for="requested-amount" class="form-label">Requested amount (INR)</label>
                  <input id="requested-amount" name="amount" class="form-control" type="number" min="1"
                    [(ngModel)]="requestedAmount" required />
                </div>
                <div class="col-12 col-md-6">
                  <label for="monthly-income" class="form-label">Monthly income (INR)</label>
                  <input id="monthly-income" name="income" class="form-control" type="number" min="1"
                    [(ngModel)]="monthlyIncome" required />
                </div>
                <div class="col-12">
                  <button class="btn btn-outline-primary" type="submit"
                    [disabled]="!profileId || analyzing() || requestedAmount <= 0 || monthlyIncome <= 0">
                    {{ analyzing() ? 'Checking…' : 'Check eligibility' }}
                  </button>
                </div>
              </form>

              @if (actionError(); as error) {
                <div class="alert alert-danger mt-3" role="alert">{{ error }}</div>
              }
              @if (analysis(); as result) {
                <section class="alert alert-info mt-3" aria-label="Eligibility estimate">
                  <h3 class="h6 fw-bold">Eligibility estimate: {{ result.eligibility }}</h3>
                  @if (result.suggestedProduct; as product) {
                    <p class="mb-1">Suggested product: {{ product.name }}</p>
                  }
                  @if (result.requiredDocuments.length) {
                    <p class="mb-1">Required documents: {{ result.requiredDocuments.join(', ') }}</p>
                  }
                  @for (reason of result.reasons; track reason) {
                    <p class="mb-1">{{ reason }}</p>
                  }
                  @if (result.suggestedProduct) {
                    <div class="row g-2 mt-2 align-items-end">
                      <div class="col-12 col-sm-4">
                        <label for="tenure" class="form-label">Draft tenure (months)</label>
                        <input id="tenure" name="tenure" class="form-control" type="number" min="1"
                          [(ngModel)]="tenureMonths" />
                      </div>
                      <div class="col-12 col-sm-auto">
                        <button class="btn btn-primary" type="button" (click)="createDraft()"
                          [disabled]="!profileId || creatingDraft() || tenureMonths <= 0">
                          {{ creatingDraft() ? 'Creating draft…' : 'Create application draft' }}
                        </button>
                      </div>
                    </div>
                  }
                  @if (draftCreated(); as draft) {
                    <p class="mt-3 mb-0" role="status">
                      Draft {{ draft.applicationId }} created ({{ draft.status }}). Required documents:
                      {{ draft.requiredDocuments.join(', ') || 'not listed' }}.
                    </p>
                  }
                </section>
              }

              <hr />
              <h2 class="h5 fw-bold">Speak with a loan officer</h2>
              <p class="text-secondary">
                Choose from live officer availability. This demo supports video consultations and branch visits only;
                audio/chat consultations and branch directions are not available.
              </p>
              <button type="button" class="btn btn-outline-primary mb-3" (click)="loadOfficers()"
                [disabled]="!profileId || loadingOfficers()">
                {{ loadingOfficers() ? 'Loading officers…' : 'Find officers and available slots' }}
              </button>
              @if (officers().length > 0) {
                <form (ngSubmit)="bookConsultation()" class="row g-3">
                  <div class="col-12 col-md-6">
                    <label for="officer" class="form-label">Officer</label>
                    <select id="officer" name="officer" class="form-select" [(ngModel)]="selectedOfficerId"
                      (ngModelChange)="onOfficerChanged()" required>
                      <option value="">Select an officer</option>
                      @for (officer of officers(); track officer.officerId) {
                        <option [value]="officer.officerId">
                          {{ officer.name }} — {{ officer.branchName }} ({{ officer.role }})
                        </option>
                      }
                    </select>
                  </div>
                  <div class="col-12 col-md-6">
                    <label for="slot" class="form-label">Available slot</label>
                    <select id="slot" name="slot" class="form-select" [(ngModel)]="selectedSlot" required>
                      <option value="">Select a slot</option>
                      @for (slot of selectedOfficer()?.availableSlots ?? []; track slot) {
                        <option [value]="slot">{{ slot | date:'medium' }}</option>
                      }
                    </select>
                  </div>
                  <div class="col-12 col-md-6">
                    <label for="consultation-mode" class="form-label">Consultation mode</label>
                    <select id="consultation-mode" name="mode" class="form-select" [(ngModel)]="consultationMode">
                      <option value="VIDEO">Video</option>
                      <option value="BRANCH_VISIT">Branch visit</option>
                    </select>
                  </div>
                  <div class="col-12">
                    <button class="btn btn-primary" type="submit"
                      [disabled]="!selectedOfficerId || !selectedSlot || booking()">
                      {{ booking() ? 'Booking…' : 'Confirm consultation booking' }}
                    </button>
                  </div>
                </form>
              }
              @if (bookingResult(); as booked) {
                <div class="alert alert-success mt-3" role="status">
                  Booking {{ booked.bookingId }} is {{ booked.status }} with {{ booked.officerId }} for
                  {{ booked.slotStart | date:'medium' }}.
                  @if (booked.mode === 'BRANCH_VISIT') {
                    <span>Branch ID: {{ booked.branchId }}. Directions are not provided in this demo.</span>
                  }
                  @if (booked.meetingLink) {
                    <span>Meeting link: <a [href]="booked.meetingLink">{{ booked.meetingLink }}</a></span>
                  }
                </div>
              }
            </section>
          </div>
        </div>
      </div>
    </main>
  `,
})
export class LoanAssistantComponent {
  private readonly api = inject(LoanAssistantApiService);
  private readonly auth = inject(AuthService);

  readonly messages = signal<AssistantTurn[]>([]);
  readonly sending = signal(false);
  readonly analyzing = signal(false);
  readonly creatingDraft = signal(false);
  readonly loadingOfficers = signal(false);
  readonly booking = signal(false);
  readonly chatError = signal('');
  readonly actionError = signal('');
  readonly analysis = signal<NeedAnalysis | null>(null);
  readonly draftCreated = signal<{
    applicationId: string;
    status: string;
    requiredDocuments: string[];
  } | null>(null);
  readonly officers = signal<LoanOfficer[]>([]);
  readonly bookingResult = signal<LoanBooking | null>(null);

  groqConsent = false;
  draftMessage = '';
  purpose = 'Kitchen renovation';
  requestedAmount = 500000;
  monthlyIncome = 50000;
  tenureMonths = 60;
  selectedOfficerId = '';
  selectedSlot = '';
  consultationMode: LoanBooking['mode'] = 'VIDEO';

  get profileId(): string | null {
    return this.auth.session()?.profileId ?? null;
  }

  selectedOfficer(): LoanOfficer | undefined {
    return this.officers().find((officer) => officer.officerId === this.selectedOfficerId);
  }

  onOfficerChanged(): void {
    this.selectedSlot = '';
  }

  sendMessage(): void {
    const message = this.draftMessage.trim();
    if (!message || !this.groqConsent || this.sending()) {
      return;
    }

    const history = this.messages().slice(-12);
    this.messages.update((messages) => [...messages, { role: 'USER', content: message }]);
    this.draftMessage = '';
    this.chatError.set('');
    this.sending.set(true);

    this.api.chat(message, history).subscribe({
      next: (response) => {
        this.messages.update((messages) => [...messages, { role: 'ASSISTANT', content: response.reply }]);
        this.sending.set(false);
      },
      error: (error: unknown) => {
        this.chatError.set(apiErrorMessage(error, 'Loan360 AI is unavailable right now. Please try again later.'));
        this.sending.set(false);
      },
    });
  }

  analyzeNeed(): void {
    const profileId = this.profileId;
    if (!profileId || this.analyzing()) {
      return;
    }
    this.actionError.set('');
    this.draftCreated.set(null);
    this.analysis.set(null);
    this.analyzing.set(true);
    this.api.analyzeNeed(profileId, this.purpose.trim(), this.monthlyIncome, this.requestedAmount).subscribe({
      next: (result) => {
        this.analysis.set(result);
        this.analyzing.set(false);
      },
      error: (error: unknown) => this.failAction(
        error, 'Could not check eligibility. Please try again.', () => this.analyzing.set(false)),
    });
  }

  createDraft(): void {
    const profileId = this.profileId;
    const product = this.analysis()?.suggestedProduct;
    if (!profileId || !product || this.creatingDraft()) {
      return;
    }
    this.actionError.set('');
    this.creatingDraft.set(true);
    this.api.createApplication(
      profileId, product.productId, this.requestedAmount, this.tenureMonths, this.purpose.trim(),
    ).subscribe({
      next: (draft) => {
        this.draftCreated.set(draft);
        this.creatingDraft.set(false);
      },
      error: (error: unknown) => this.failAction(
        error, 'Could not create an application draft. Please try again.', () => this.creatingDraft.set(false)),
    });
  }

  loadOfficers(): void {
    if (!this.profileId || this.loadingOfficers()) {
      return;
    }
    this.actionError.set('');
    this.loadingOfficers.set(true);
    this.api.listOfficers().subscribe({
      next: (officers) => {
        this.officers.set(officers);
        this.selectedOfficerId = '';
        this.selectedSlot = '';
        if (officers.length === 0) {
          this.actionError.set('No officers or available slots were found.');
        }
        this.loadingOfficers.set(false);
      },
      error: (error: unknown) => this.failAction(
        error, 'Could not load officers. Please try again.', () => this.loadingOfficers.set(false)),
    });
  }

  bookConsultation(): void {
    const profileId = this.profileId;
    if (!profileId || !this.selectedOfficerId || !this.selectedSlot || this.booking()) {
      return;
    }
    this.actionError.set('');
    this.booking.set(true);
    this.api.createBooking(
      profileId, this.selectedOfficerId, this.consultationMode, this.selectedSlot,
      this.purpose.trim().slice(0, 255),
    ).subscribe({
      next: (result) => {
        this.bookingResult.set(result);
        this.booking.set(false);
      },
      error: (error: unknown) => this.failAction(
        error, 'Could not book this slot. Refresh availability and retry.', () => this.booking.set(false)),
    });
  }

  private failAction(error: unknown, fallback: string, finish: () => void): void {
    this.actionError.set(apiErrorMessage(error, fallback));
    finish();
  }
}

function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse && typeof error.error?.message === 'string') {
    return error.error.message;
  }
  return fallback;
}

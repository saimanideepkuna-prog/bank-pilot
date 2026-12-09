import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../core/auth/api-base-url';
import { AuthService } from '../../core/auth/auth.service';
import { LoanAssistantComponent } from './loan-assistant.component';
import { LoanAssistantApiService } from './loan-assistant-api.service';

describe('LoanAssistantComponent', () => {
  let fixture: ComponentFixture<LoanAssistantComponent>;
  let component: LoanAssistantComponent;
  let http: HttpTestingController;

  beforeEach(async () => {
    sessionStorage.setItem('bankpilot.session', JSON.stringify({
      userId: 'user-1',
      userType: 'CUSTOMER',
      username: 'aisha',
      apiKey: 'test-api-key',
      profileId: 'profile-1',
    }));

    await TestBed.configureTestingModule({
      imports: [LoanAssistantComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api/v1' },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(LoanAssistantComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('requires explicit consent before sending a chat message', () => {
    component.draftMessage = 'I need a 5 lakh renovation loan.';
    component.sendMessage();

    http.expectNone('/api/v1/loan-assistant/chat');
    expect(component.messages()).toEqual([]);
  });

  it('does not make assistant actions available without a customer profile', () => {
    TestBed.inject(AuthService).logout();

    expect(component.profileId).toBeNull();
    component.analyzeNeed();
    component.loadOfficers();
    component.bookConsultation();

    http.expectNone('/api/v1/loan-needs/analyze');
    http.expectNone('/api/v1/officers');
    http.expectNone('/api/v1/bookings');
  });

  it('does not send API requests without a stored API key', () => {
    TestBed.inject(AuthService).logout();
    const api = TestBed.inject(LoanAssistantApiService);

    expect(() => api.chat('Can I apply?', [])).toThrowError('An authenticated BankPilot session is required.');
    http.expectNone('/api/v1/loan-assistant/chat');
  });

  it('sends consented chat with the API key and displays the reply', () => {
    component.groqConsent = true;
    component.draftMessage = 'I need a 5 lakh renovation loan.';
    component.sendMessage();

    const request = http.expectOne('/api/v1/loan-assistant/chat');
    expect(request.request.headers.get('x-api-key')).toBe('test-api-key');
    expect(request.request.body).toEqual({
      message: 'I need a 5 lakh renovation loan.',
      history: [],
      groqConsent: true,
    });
    request.flush({ reply: 'I can help with that.', model: 'llama-test-model' });

    expect(component.messages()).toEqual([
      { role: 'USER', content: 'I need a 5 lakh renovation loan.' },
      { role: 'ASSISTANT', content: 'I can help with that.' },
    ]);
    expect(component.sending()).toBeFalse();
  });

  it('uses the existing eligibility, draft application, officer and booking APIs', () => {
    component.analyzeNeed();
    const analysis = http.expectOne('/api/v1/loan-needs/analyze');
    expect(analysis.request.body).toEqual({
      profileId: 'profile-1',
      description: 'Kitchen renovation',
      monthlyIncome: 50000,
      requestedAmount: 500000,
    });
    analysis.flush({
      suggestedCategory: 'PERSONAL',
      suggestedProduct: {
        productId: 'personal-1',
        name: 'Personal Loan',
        category: 'PERSONAL',
        requiredDocuments: ['ID_PROOF'],
      },
      requiredDocuments: ['ID_PROOF'],
      eligibility: 'LIKELY_ELIGIBLE',
      estimatedOffer: null,
      reasons: ['Income fits the selected product criteria.'],
    });
    expect(component.analysis()?.eligibility).toBe('LIKELY_ELIGIBLE');

    component.createDraft();
    const draft = http.expectOne('/api/v1/loan-applications');
    expect(draft.request.body).toEqual({
      profileId: 'profile-1',
      productId: 'personal-1',
      requestedAmount: 500000,
      tenureMonths: 60,
      purpose: 'Kitchen renovation',
    });
    draft.flush({
      applicationId: 'application-1',
      productId: 'personal-1',
      requestedAmount: 500000,
      status: 'DRAFT',
      requiredDocuments: ['ID_PROOF'],
    });

    component.loadOfficers();
    const officers = http.expectOne('/api/v1/officers');
    officers.flush([{
      officerId: 'officer-1',
      name: 'Loan Officer',
      role: 'LOAN_OFFICER',
      specializations: ['PERSONAL'],
      branchId: 'branch-1',
      branchName: 'Central Branch',
      availableSlots: ['2030-01-01T10:00:00Z'],
    }]);
    component.selectedOfficerId = 'officer-1';
    component.selectedSlot = '2030-01-01T10:00:00Z';
    component.bookConsultation();

    const booking = http.expectOne('/api/v1/bookings');
    expect(booking.request.body).toEqual({
      profileId: 'profile-1',
      officerId: 'officer-1',
      mode: 'VIDEO',
      slotStart: '2030-01-01T10:00:00Z',
      topic: 'Kitchen renovation',
    });
    booking.flush({
      bookingId: 'booking-1',
      officerId: 'officer-1',
      mode: 'VIDEO',
      slotStart: '2030-01-01T10:00:00Z',
      status: 'CONFIRMED',
      meetingLink: 'https://meet.example.test/1',
      branchId: null,
    });
    expect(component.bookingResult()?.bookingId).toBe('booking-1');
  });

  it('shows a useful error when Groq is unavailable', () => {
    component.groqConsent = true;
    component.draftMessage = 'Can I apply?';
    component.sendMessage();

    http.expectOne('/api/v1/loan-assistant/chat').flush(
      { code: 'AI_ASSISTANT_UNAVAILABLE', message: 'AI assistant is temporarily unavailable' },
      { status: 503, statusText: 'Service Unavailable' },
    );

    expect(component.chatError()).toBe('AI assistant is temporarily unavailable');
    expect(component.sending()).toBeFalse();
  });

  it('uses a fallback chat error when the API response has no message', () => {
    component.groqConsent = true;
    component.draftMessage = 'Can I apply?';
    component.sendMessage();

    http.expectOne('/api/v1/loan-assistant/chat').flush(
      { code: 'INTERNAL_ERROR' },
      { status: 500, statusText: 'Internal Server Error' },
    );

    expect(component.chatError()).toBe('Loan360 AI is unavailable right now. Please try again later.');
  });

  it('reports when the live officer API returns no available officers', () => {
    component.loadOfficers();
    http.expectOne('/api/v1/officers').flush([]);

    expect(component.actionError()).toBe('No officers or available slots were found.');
    expect(component.officers()).toEqual([]);
  });
});

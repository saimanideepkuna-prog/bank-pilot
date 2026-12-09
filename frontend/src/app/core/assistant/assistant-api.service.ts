import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../auth/api-base-url';

export interface ChatHistoryEntry {
  role: 'user' | 'assistant';
  content: string;
}

export interface ChatRequest {
  message: string;
  history: ChatHistoryEntry[];
}

export interface ChatResponse {
  reply: string;
  model: string;
}

/**
 * Service for AI assistant chat interactions.
 */
@Injectable({ providedIn: 'root' })
export class AssistantApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  /**
   * Send a message to the AI assistant and get a response.
   *
   * @param request the chat request containing message and history
   * @returns observable of chat response
   */
  chat(request: ChatRequest): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(`${this.baseUrl}/api/v1/assistant/chat`, request);
  }
}

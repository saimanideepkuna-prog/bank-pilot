import { InjectionToken } from '@angular/core';

import { ApplicationStatusValue } from '../loan/loan.models';

/** Types for the notification API (docs/api/03-notification-status-api.yaml). Status types live in loan.models. */

export type NotificationType = 'EMI_REMINDER' | 'KYC_RENEWAL' | 'DOCUMENT_REQUEST' | 'STATUS_UPDATE' | 'URGENT_ALERT';

export type ApplicationPriorityValue = 'NORMAL' | 'URGENT';

/** Response item of GET /profiles/{profileId}/notifications and PUT /notifications/{notificationId}/read. */
export interface AppNotification {
  notificationId: string;
  profileId: string;
  type: NotificationType;
  title: string;
  message: string;
  applicationId: string | null;
  read: boolean;
  createdAt: string;
}

/** Body of PUT /loan-applications/{applicationId}/priority. */
export interface SetPriorityRequest {
  priority: ApplicationPriorityValue;
  reason?: string;
  deadline?: string;
}

/** Response of PUT /loan-applications/{applicationId}/priority. */
export interface PriorityResult {
  applicationId: string;
  priority: ApplicationPriorityValue;
  deadline: string | null;
  alternativeSuggestions: string[];
}

export interface NotificationFilter {
  unreadOnly?: boolean;
  type?: NotificationType | null;
}

export const NOTIFICATION_TYPES: readonly NotificationType[] = [
  'EMI_REMINDER',
  'KYC_RENEWAL',
  'DOCUMENT_REQUEST',
  'STATUS_UPDATE',
  'URGENT_ALERT',
];

export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  EMI_REMINDER: 'EMI reminder',
  KYC_RENEWAL: 'KYC renewal',
  DOCUMENT_REQUEST: 'Document request',
  STATUS_UPDATE: 'Status update',
  URGENT_ALERT: 'Urgent alert',
};

export const APPLICATION_STATUS_LABELS: Record<ApplicationStatusValue, string> = {
  DRAFT: 'Draft',
  SUBMITTED: 'Submitted',
  UNDER_REVIEW: 'Under review',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  DISBURSED: 'Disbursed',
};

/** How often the notifications and tracked application status are refreshed ("real-time response" requirement). */
export const NOTIFICATION_POLL_INTERVAL_MS = new InjectionToken<number>('NOTIFICATION_POLL_INTERVAL_MS', {
  providedIn: 'root',
  factory: () => 5000,
});

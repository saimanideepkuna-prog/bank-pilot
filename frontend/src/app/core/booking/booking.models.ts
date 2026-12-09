/** Types for the Officer Booking API (docs/api/04-officer-booking-api.yaml). */

import { LoanCategory } from '../loan/loan.models';

export type LocationType = 'BRANCH' | 'ATM' | 'PARTNER_OFFICE';

/** ProductCategory from the Officer API is the same as LoanCategory. */
export type ProductCategory = LoanCategory;

export type OfficerRole = 'RELATIONSHIP_MANAGER' | 'LOAN_OFFICER';

export type ConsultationMode = 'VIDEO' | 'BRANCH_VISIT';

export type BookingStatus = 'CONFIRMED' | 'CANCELLED' | 'COMPLETED';

export type TargetType = 'AI_GUIDANCE' | 'CONSULTATION';

export interface Branch {
  branchId: string;
  name: string;
  locationType: LocationType;
  address: string;
  pinCode: string;
  latitude: number;
  longitude: number;
  distanceKm: number;
  workingHours: string;
  services: string[];
}

export interface Officer {
  officerId: string;
  name: string;
  role: OfficerRole;
  specializations: ProductCategory[];
  branchId: string;
  branchName: string;
  email: string;
  phone: string;
  availableSlots: string[];
}

/** Body of POST /bookings. */
export interface CreateBookingRequest {
  profileId: string;
  officerId: string;
  applicationId?: string;
  mode: ConsultationMode;
  slotStart: string;
  topic?: string;
}

export interface Booking {
  bookingId: string;
  profileId: string;
  officerId: string;
  applicationId: string | null;
  mode: ConsultationMode;
  slotStart: string;
  status: BookingStatus;
  meetingLink: string | null;
  branchId: string | null;
  topic?: string;
}

/** Body of POST /feedback. */
export interface CreateFeedbackRequest {
  profileId: string;
  targetType: TargetType;
  targetId: string;
  rating: number;
  comment?: string;
}

export interface Feedback {
  feedbackId: string;
  profileId: string;
  targetType: TargetType;
  targetId: string;
  rating: number;
  comment?: string;
  createdAt: string;
}

export const LOCATION_TYPE_LABELS: Record<LocationType, string> = {
  BRANCH: 'Branch',
  ATM: 'ATM',
  PARTNER_OFFICE: 'Partner Office',
};

/** Re-export LOAN_CATEGORY_LABELS as PRODUCT_CATEGORY_LABELS for consistency with API naming. */
import { LOAN_CATEGORY_LABELS } from '../loan/loan.models';
export const PRODUCT_CATEGORY_LABELS: Record<ProductCategory, string> = LOAN_CATEGORY_LABELS;

export const OFFICER_ROLE_LABELS: Record<OfficerRole, string> = {
  RELATIONSHIP_MANAGER: 'Relationship Manager',
  LOAN_OFFICER: 'Loan Officer',
};

export const CONSULTATION_MODE_LABELS: Record<ConsultationMode, string> = {
  VIDEO: 'Video Consultation',
  BRANCH_VISIT: 'Branch Visit',
};

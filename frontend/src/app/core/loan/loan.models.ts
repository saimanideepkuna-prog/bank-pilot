/** Types for the Loan Application API (docs/api/02-loan-application-api.yaml), the Profile API and the status API. */

export type LoanCategory = 'HOME' | 'PERSONAL' | 'BUSINESS' | 'VEHICLE' | 'EDUCATION';

export type DocumentType = 'ID_PROOF' | 'ADDRESS_PROOF' | 'SALARY_SLIP' | 'BANK_STATEMENT' | 'OTHER';

export type ValidationStatus = 'PENDING' | 'VALID' | 'INVALID' | 'NEEDS_REVIEW';

export type Eligibility = 'LIKELY_ELIGIBLE' | 'MAYBE_ELIGIBLE' | 'NOT_ELIGIBLE';

export type ApplicationStatusValue = 'DRAFT' | 'SUBMITTED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'DISBURSED';

export type CustomerTier = 'STANDARD' | 'PREMIUM';

export type ProfileTypeValue = 'INDIVIDUAL' | 'JOINT' | 'SMALL_BUSINESS';

export interface Profile {
  profileId: string;
  profileType: ProfileTypeValue;
  name: string;
  email: string;
  phone: string;
  tier: CustomerTier;
  createdAt: string;
}

export interface LoanProduct {
  productId: string;
  name: string;
  category: LoanCategory;
  minAmount?: number;
  maxAmount?: number;
  interestRateFrom?: number;
  interestRateTo?: number;
  processingFeePercent?: number;
  prepaymentTerms?: string;
  collateralRequired?: boolean;
  minMonthlyIncome?: number;
  requiredDocuments?: DocumentType[];
}

/** Body of POST /loan-needs/analyze. Income and amount are optional. */
export interface AnalyzeNeedRequest {
  profileId: string;
  description: string;
  monthlyIncome?: number;
  requestedAmount?: number;
}

export interface EstimatedOffer {
  amount: number;
  interestRate: number;
  tenureMonths: number;
  emi: number;
}

export interface NeedAnalysis {
  suggestedCategory: LoanCategory;
  suggestedProduct: LoanProduct;
  requiredDocuments: DocumentType[];
  eligibility: Eligibility;
  estimatedOffer?: EstimatedOffer;
  reasons: string[];
}

/** Body of POST /loan-applications. */
export interface CreateLoanApplicationRequest {
  profileId: string;
  productId: string;
  requestedAmount: number;
  tenureMonths: number;
  purpose?: string;
}

export interface LoanApplication {
  applicationId: string;
  profileId: string;
  productId: string;
  requestedAmount: number;
  tenureMonths: number;
  purpose?: string;
  status: ApplicationStatusValue;
  loanAccountNumber: string | null;
  requiredDocuments: DocumentType[];
  createdAt: string;
}

/** Response of POST /loan-applications/{applicationId}/documents. */
export interface LoanDocument {
  documentId: string;
  applicationId: string;
  documentType: DocumentType;
  fileName: string;
  validationStatus: ValidationStatus;
  uploadedAt: string;
}

export interface DocumentValidation {
  documentId: string;
  documentType: DocumentType;
  validationStatus: ValidationStatus;
  issues: string[];
}

/** Response of GET /loan-applications/{applicationId}/status (docs/api/03-notification-status-api.yaml). */
export interface ApplicationStatus {
  applicationId: string;
  status: ApplicationStatusValue;
  priority: 'NORMAL' | 'URGENT';
  documents: DocumentValidation[];
  pendingItems: string[];
  nextStep: string;
  updatedAt: string;
}

export const DOCUMENT_TYPES: readonly DocumentType[] = [
  'ID_PROOF',
  'ADDRESS_PROOF',
  'SALARY_SLIP',
  'BANK_STATEMENT',
  'OTHER',
];

export const DOCUMENT_LABELS: Record<DocumentType, string> = {
  ID_PROOF: 'ID proof',
  ADDRESS_PROOF: 'Address proof',
  SALARY_SLIP: 'Salary slip',
  BANK_STATEMENT: 'Bank statement',
  OTHER: 'Other document',
};

export const LOAN_CATEGORY_LABELS: Record<LoanCategory, string> = {
  HOME: 'Home',
  PERSONAL: 'Personal',
  BUSINESS: 'Business',
  VEHICLE: 'Vehicle',
  EDUCATION: 'Education',
};

export const ELIGIBILITY_LABELS: Record<Eligibility, string> = {
  LIKELY_ELIGIBLE: 'Likely eligible',
  MAYBE_ELIGIBLE: 'May be eligible',
  NOT_ELIGIBLE: 'Not eligible',
};

export const VALIDATION_LABELS: Record<ValidationStatus, string> = {
  PENDING: 'Pending',
  VALID: 'Valid',
  INVALID: 'Invalid',
  NEEDS_REVIEW: 'Needs review',
};

/** Notification types from docs/api/03-notification-status-api.yaml */
export type NotificationType = 'EMI_REMINDER' | 'KYC_RENEWAL' | 'DOCUMENT_REQUEST' | 'STATUS_UPDATE' | 'URGENT_ALERT';

/** Notification model from docs/api/03-notification-status-api.yaml */
export interface Notification {
  notificationId: string;
  profileId: string;
  type: NotificationType;
  title: string;
  message: string;
  applicationId: string | null;
  read: boolean;
  createdAt: string;
}

export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  EMI_REMINDER: 'EMI Reminder',
  KYC_RENEWAL: 'KYC Renewal',
  DOCUMENT_REQUEST: 'Document Request',
  STATUS_UPDATE: 'Status Update',
  URGENT_ALERT: 'Urgent Alert',
};

export const NOTIFICATION_TYPE_ICONS: Record<NotificationType, string> = {
  EMI_REMINDER: '💰',
  KYC_RENEWAL: '📋',
  DOCUMENT_REQUEST: '📄',
  STATUS_UPDATE: '📢',
  URGENT_ALERT: '⚠️',
};

import { ProfileType } from '../auth/auth.models';

export type Tier = 'STANDARD' | 'PREMIUM';

/** GET /profiles/{profileId}. Profile type and tier come from the backend. */
export interface Profile {
  profileId: string;
  profileType: ProfileType;
  name: string;
  email: string;
  phone: string;
  tier: Tier;
  createdAt: string;
}

export type LinkedProductType = 'ACCOUNT' | 'LOAN' | 'CARD';

/** GET /profiles/{profileId}/linked-products. `balance` is the outstanding amount for loans. */
export interface LinkedProduct {
  linkId: string;
  profileId: string;
  productType: LinkedProductType;
  productNumber: string;
  applicationId: string | null;
  status: 'ACTIVE' | 'CLOSED';
  balance: number;
  currency: string;
}

export type NotificationType = 'EMI_REMINDER' | 'KYC_RENEWAL' | 'DOCUMENT_REQUEST' | 'STATUS_UPDATE' | 'URGENT_ALERT';

/** GET /profiles/{profileId}/notifications. */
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

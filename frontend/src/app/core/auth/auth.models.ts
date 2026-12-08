export type UserType = 'CUSTOMER' | 'BANK_EMPLOYEE';

/** Body of POST /auth/login (see docs/api/05-auth-api.yaml). */
export interface LoginRequest {
  username: string;
  password: string;
}

/** Body of POST /auth/signup. `employeeId` is required when userType is BANK_EMPLOYEE. */
export interface SignUpRequest {
  userType: UserType;
  name: string;
  email: string;
  phone: string;
  username: string;
  password: string;
  employeeId?: string;
}

/** Customer profile type from the requirements. Kept in the browser only; the backend does not store it yet. */
export type ProfileType = 'INDIVIDUAL' | 'JOINT' | 'SMALL_BUSINESS';

/** Response of POST /auth/login and POST /auth/signup. `apiKey` is sent as the x-api-key header on every other call. */
export interface AuthSession {
  userId: string;
  userType: UserType;
  username: string;
  apiKey: string;
  profileId: string | null;
  /** Set on the frontend only, from the signup form. */
  profileType?: ProfileType;
}

/** Error body returned by the API on 400, 401 and 409. */
export interface ApiErrorBody {
  code: string;
  message: string;
}

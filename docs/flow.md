# BankPilot Demo Journey: "Priya needs a home renovation loan"

End-to-end flow across the five API contracts in [docs/api](api). Base URL: `http://localhost:8080/api/v1`. Every call except sign-up and login needs an `x-api-key` header.

| Contract | File |
|---|---|
| Auth | [05-auth-api.yaml](api/05-auth-api.yaml) |
| Customer Profile | [01-customer-profile-api.yaml](api/01-customer-profile-api.yaml) |
| Loan Application | [02-loan-application-api.yaml](api/02-loan-application-api.yaml) |
| Notifications and Status | [03-notification-status-api.yaml](api/03-notification-status-api.yaml) |
| Officer Booking | [04-officer-booking-api.yaml](api/04-officer-booking-api.yaml) |

## Journey

| Act | Story | API call | What the audience sees |
|---|---|---|---|
| 1. Onboard | Priya signs up as a customer | `POST /auth/signup` (`userType: CUSTOMER`), then `GET /profiles/{profileId}` | An `apiKey` to send as `x-api-key` on every following call, her `profileId`, and the profile with tier. |
| 2. Get guidance | She describes her need | `POST /loan-needs/analyze` | A suggested product, required documents, likely eligibility and reasons. |
| 3. Apply | She starts an application | `POST /loan-applications` | A `DRAFT` application. |
| 4. Documents | She uploads salary slip and ID, but not address proof | `POST /loan-applications/{applicationId}/documents` (twice), then `GET /loan-applications/{applicationId}/status` | The salary slip flagged `NEEDS_REVIEW` for an income mismatch, and "Upload ADDRESS_PROOF" as pending. |
| 5. Nudge | She gets a reminder | `GET /profiles/{profileId}/notifications` | A document-request notification. |
| 6. Complete | She uploads the last document and submits | `POST /loan-applications/{applicationId}/documents`, then `POST /loan-applications/{applicationId}/submit` | Status moves to `SUBMITTED`. |
| 7. Human help | She wants advice on her case | `GET /branches?pinCode=...`, `GET /officers?productCategory=...&branchId=...`, `POST /bookings` with `applicationId` and `mode: VIDEO` | The nearest branch, the matching officer with slots, and a confirmed booking with a meeting link. |
| 8. Urgency | She needs the money soon | `PUT /loan-applications/{applicationId}/priority` | `URGENT`, plus alternatives such as a top-up or overdraft. |
| 9. Track | The loan progresses | `GET /loan-applications/{applicationId}/status`, then `GET /profiles/{profileId}/notifications` | `UNDER_REVIEW`, `APPROVED`, then `DISBURSED`, with notifications. |
| 10. Outcome | She checks her loans | `GET /profiles/{profileId}/linked-products` | A new `LOAN` entry with `loanAccountNumber`, linked to the application. |
| 11. Feedback | She rates the experience | `POST /feedback` | A recorded rating. |

## IDs passed between steps

```
POST /auth/signup ──► apiKey  (sent as x-api-key on every call below)
      │
      └──► profileId ──► POST /loan-needs/analyze ──► productId
              │                                           │
              ├──► POST /loan-applications ◄──────────────┘
              │         │ applicationId
              │         ├──► POST .../documents, POST .../submit
              │         ├──► GET .../status, PUT .../priority
              │         └──► (on DISBURSED) loanAccountNumber ──► GET /profiles/{id}/linked-products
              ├──► GET /profiles/{id}/notifications
              └──► POST /bookings (optional applicationId) ──► bookingId ──► POST /feedback
```

| ID | Created by | Used by |
|---|---|---|
| `apiKey` | `POST /auth/signup` or `POST /auth/login` | `x-api-key` header on every other call |
| `profileId` | `POST /auth/signup` (customers), or `POST /profiles` for additional profiles | analyze, create application, notifications, linked products, bookings, feedback |
| `productId` | `POST /loan-needs/analyze` (`suggestedProduct`) or `GET /loan-products` | `POST /loan-applications` |
| `applicationId` | `POST /loan-applications` | documents, submit, status, priority, bookings (optional), feedback (`AI_GUIDANCE`) |
| `branchId` | `GET /branches` | `GET /officers` filter |
| `officerId` | `GET /officers` | `POST /bookings` |
| `bookingId` | `POST /bookings` | `POST /feedback` (`CONSULTATION`) |

## Notes for UI development

- **API key:** send `x-api-key: <apiKey>` on every call except `POST /auth/signup` and `POST /auth/login`. A missing or invalid key returns 401. Returning users call `POST /auth/login` to get a new key (the old one stops working), and `GET /auth/me` checks a stored key and returns `userType`.
- **User types:** `CUSTOMER` and `BANK_EMPLOYEE` (employees also provide `employeeId`). A customer sign-up creates the customer profile automatically, so the demo does not call `POST /profiles`. It is only needed for additional profiles.
- **Application status values:** `DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `DISBURSED`.
- **Submit:** `POST .../submit` returns 409 if required documents are missing. Use the `pendingItems` list from the status API to guide the user.
- **Status progression:** the contracts have no endpoint that moves an application to `UNDER_REVIEW`, `APPROVED` or `DISBURSED`. The backend advances status on its own for the demo. Poll the status and notifications APIs to show progress.
- **Linked loans:** a `LOAN` entry appears in `linked-products` only after the application is `DISBURSED`.
- **Seed data:** the backend provides sample loan products, branches and officers with slots, so lists are not empty.
- **Mocked AI:** need analysis and document validation return mocked results. One salary slip returns `NEEDS_REVIEW` to demonstrate validation issues.
- **Errors:** all APIs return `{ "code": "...", "message": "..." }` on 400, 404 and 409.

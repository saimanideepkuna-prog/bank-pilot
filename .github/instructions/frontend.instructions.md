---
name: "Frontend Conventions"
description: "Angular 18 architecture, clean-code, UI, API-alignment and test conventions for the BankPilot frontend."
applyTo: "frontend/**"
---

# Frontend Conventions (Angular 18)

Applies to everything under `frontend/`. The Frontend Developer agent and any other session editing the frontend follow these rules.

## Align with the backend API

- `docs/api/*.yaml` is the contract for paths, request and response fields, enums and status codes. `docs/flow.md` is the end-to-end journey, and `docs/loan-application.html` is the visual and wording reference. Where the backend in `backend/bankpilot-app` is stricter than the contract (for example a 400 for a non-UUID id on a GET), follow the backend and report the difference.
- Call the API only through `API_BASE_URL` (`/api/v1`, forwarded to the backend on port 8080 by `proxy.conf.json`). Never hardcode `http://localhost:8080` or add CORS workarounds.
- Authentication is the `x-api-key` header, attached by `apiKeyInterceptor` to every call except `POST /auth/signup` and `POST /auth/login`. Do not set it by hand. A 401 already ends the session and redirects to `/login`; do not repeat that handling in components.
- Every error body is `{ code, message }`. Key behavior off `code`, never off message text, and fall back to the server `message` for a code you do not recognise. Extend the shared `apiErrorMessage()` helper instead of writing per-component error handling, and map status 0 to a "server unreachable" message.
- A 400 carries only the first validation message (sorted alphabetically), so it cannot be attached to a specific field. Show it as a form-level message and validate fields client-side first.
- Money is INR. Reuse `RupeeInputDirective`, `RupeesPipe` and `formatRupees` from `core/loan/rupees.ts` instead of formatting amounts again.
- Document upload is `multipart/form-data` with parts `documentType` and `file`. Let the browser set the `Content-Type` boundary; never set it manually.
- The backend advances a submitted application on its own (`SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `DISBURSED`). No endpoint triggers these steps, so poll `GET /loan-applications/{id}/status` and the notifications endpoint, stop at `DISBURSED` or `REJECTED`, and stop polling when the component is destroyed. A `LOAN` entry appears in `linked-products` only after `DISBURSED`.

### Backend facts that can change

These values were read from the backend when this file was written. Re-read the source before relying on them:

| Fact | Source |
| --- | --- |
| Error codes and statuses: `BAD_REQUEST` (400), `NOT_FOUND` (404), `UNAUTHORIZED` and `INVALID_CREDENTIALS` (401), `USERNAME_TAKEN`, `APPLICATION_NOT_DRAFT`, `DOCUMENTS_MISSING`, `INVALID_STATUS_TRANSITION`, `SLOT_UNAVAILABLE` and `CONFLICT` (409, `CONFLICT` is safe to retry), `PAYLOAD_TOO_LARGE` (413), `INTERNAL_ERROR` (500) | `backend/bankpilot-app/src/main/java/com/bankpilot/exception/GlobalExceptionHandler.java` and each `*Exception` class |
| Field limits: strings at most 255 characters (`description` 2000, `comment` 1000), username 4 to 255, password at least 8 and at most 72 bytes, `rating` 1 to 5, amounts and `tenureMonths` positive, `requestedAmount` within the product's `minAmount` and `maxAmount` | the `*Request` DTOs under `backend/bankpilot-app/src/main/java/com/bankpilot/*/dto` and `LoanApplicationServiceImpl` |
| Upload limit of 10 MB per file and 12 MB per request; status advances about every 5 seconds | `backend/bankpilot-app/src/main/resources/application.yml` |

Mirror the field limits in forms so users see problems before submitting, without replacing server validation. Reuse the existing `passwordWithinBcryptLimit` validator for the password byte limit.

## Angular 18 architecture

- Standalone components only, with no NgModules. Use `inject()` for dependency injection, and functional guards and interceptors (`CanActivateFn`, `HttpInterceptorFn`).
- Use `@if`, `@for` and `@switch` in templates, not `*ngIf` or `*ngFor`.
- Use `signal()` and `computed()` for component and feature state. Keep RxJS for HTTP calls and genuine event streams, and convert at the edge.
- Layout: `core/` for singleton services, guards, interceptors and shared models (`core/auth`, `core/loan`); `features/<feature>/` for route-level components, step components and feature-local stores; `shared/` for reusable presentational components.
- File suffixes: `*.component.ts`, `*.service.ts`, `*.directive.ts`, `*.guard.ts`, `*.interceptor.ts`, `*.validator.ts`, `*.models.ts`, `*.store.ts`.
- Routes: give every route a `title` in the form `<Page> | Loan360 AI`, and protect authenticated routes with `authGuard`, as `app.routes.ts` does.

## Clean code

- Reuse before adding: `AuthService`, `LoanApiService`, `MfaService`, `authGuard`, `apiKeyInterceptor`, `loan.models.ts` and the existing validators. Add a new API method to the service that owns that API area instead of calling `HttpClient` from a component.
- One TypeScript type per backend concept. `LoanCategory` also covers the officer API's `ProductCategory` (same five values), and `DocumentType` and `ValidationStatus` live once in `core/loan/loan.models.ts`. Model enums as string-literal unions, as the existing code does.
- Keep components thin: they bind state and handle events. Put logic in services, stores or small pure functions that can be tested without `TestBed`.
- One responsibility per component, service and function. Use descriptive names, no `any`, and explicit return types on public methods. Keep `strictTemplates` clean.
- Use typed Reactive Forms with named validator functions and matching message helpers, as `money.validator.ts` and `password.validator.ts` do.
- Add a short JSDoc to each exported model, service and function that names the contract file it follows (for example `docs/api/02-loan-application-api.yaml`).
- Do not add libraries, state-management frameworks, or lint and format tooling. None exists for `frontend/` today; report that as a known limitation instead of adding it.

## UI, accessibility and safety

- Use Bootstrap 5.3, which is already loaded globally, and match `docs/loan-application.html`. Keep component styles small; the production build fails a component style above 4 kB.
- Give every input a `<label>`, announce error messages (`role="alert"` or `aria-describedby`), use real `<button>` elements, and make every action keyboard operable.
- Disable a submit button while its request is in flight so a request is not sent twice.
- Render server text with interpolation only. Do not use `innerHTML` or `bypassSecurityTrust*`.
- Keep the API key inside `AuthService`. Do not log it, copy it elsewhere, or put it in a URL.

## Tests

- Jasmine and Karma. Add tests for successful behavior and for meaningful failure and boundary behavior: validation errors, each relevant backend error code, empty results, and 401 handling where auth is touched.
- Use `TestBed` with standalone providers, `provideHttpClient` with `provideHttpClientTesting`, and `HttpTestingController` (`expectOne(...).flush(...)`, `verify()` in `afterEach`). Test directives through a local `HostComponent`, assert navigation with `spyOn(router, 'navigateByUrl')`, and clear `sessionStorage` between tests.
- Place each spec beside the file under test as `<name>.spec.ts`.
- Never weaken assertions or delete tests to reach a coverage figure.

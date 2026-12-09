# Implementation Plan: Officer Booking & Consultation (Act 7)

**Branch**: TBD (will be feature/<JIRA-KEY>-officer-booking)  
**Base Branch**: `feature/backend-impl`  
**Area**: frontend/src/app/features/officer-booking

## Overview

Enable customers to find nearby bank branches, select a matching loan officer based on product specialization and availability, and book either a video consultation or an in-person branch visit. This is act 7 of the demo journey where the customer seeks human guidance about their loan application.

The backend APIs already exist and are documented in `docs/api/04-officer-booking-api.yaml`.

## Requirements Summary

### Functional Requirements
- FR-1: Branch Search - search by PIN code or lat/long with optional radius and location type
- FR-2: Officer Selection - list officers filtered by product category and branch ID
- FR-3: Booking Creation - select time slot and consultation mode (VIDEO or BRANCH_VISIT)
- FR-4: Booking Confirmation - display booking ID, slot, status, meeting link or branch details
- FR-5: Error Handling - handle 409 SLOT_UNAVAILABLE, 400, 401, empty states
- FR-6: Data Flow - requires profileId from auth context, may reference applicationId from loan application

### Non-Functional Requirements
- NFR-1: Usability - Bootstrap 5.3 styling, clear form validation, intuitive flow, loading states
- NFR-2: Performance - branch search results within 2 seconds
- NFR-3: Security - x-api-key header on all API calls
- NFR-4: Reliability - graceful network error handling, empty state handling
- NFR-5: Testability - positive and negative test journeys, ≥80% coverage
- NFR-6: Integration - base URL http://localhost:8080/api/v1, handle 409 SLOT_UNAVAILABLE

### Acceptance Criteria
- AC-1: Branch search validates PIN code or coordinates required, displays results sorted by distance
- AC-2: Officer listing filters by product category and branchId, displays officers with slots
- AC-3: Booking submission calls POST /bookings with all required fields
- AC-4: Booking confirmation displays booking ID, slot, status, meeting link or branch details, stores booking ID
- AC-5: 409 SLOT_UNAVAILABLE shows error and refreshes slots
- AC-6: Empty states and 400 errors display appropriate messages, booking ID retained for feedback flow

## Task Table

| ID | Title | Area | Priority | Depends On | Status |
|----|-------|------|----------|------------|--------|
| T1 | Create booking models and types | frontend | High | None | Ready |
| T2 | Create booking API service | frontend | High | T1 | Blocked (waiting on T1) |
| T3 | Create branch search component | frontend | High | T2 | Blocked (waiting on T2) |
| T4 | Create officer selection component | frontend | High | T2 | Blocked (waiting on T2) |
| T5 | Create booking form component | frontend | High | T2, T4 | Blocked (waiting on T2, T4) |
| T6 | Create booking confirmation component | frontend | High | T2 | Blocked (waiting on T2) |
| T7 | Create officer booking container component | frontend | High | T3, T4, T5, T6 | Blocked (waiting on T3, T4, T5, T6) |
| T8 | Add officer booking route and navigation | frontend | High | T7 | Blocked (waiting on T7) |
| T9 | Integrate with loan journey completion | frontend | Medium | T8 | Blocked (waiting on T8) |
| T10 | Create branch search component tests | frontend | High | T3 | Blocked (waiting on T3) |
| T11 | Create officer selection component tests | frontend | High | T4 | Blocked (waiting on T4) |
| T12 | Create booking form component tests | frontend | High | T5 | Blocked (waiting on T5) |
| T13 | Create booking confirmation component tests | frontend | High | T6 | Blocked (waiting on T6) |
| T14 | Create officer booking container component tests | frontend | High | T7 | Blocked (waiting on T7) |
| T15 | Create booking API service tests | frontend | High | T2 | Blocked (waiting on T2) |
| T16 | Validate acceptance criteria | frontend | High | T10, T11, T12, T13, T14, T15 | Blocked (waiting on T10, T11, T12, T13, T14, T15) |
| T17 | Final validation and coverage check | frontend | High | T16 | Blocked (waiting on T16) |

## Task Details

### T1: Create booking models and types
**Status**: Ready  
**Depends on**: None  
**Priority**: High  
**Files**: `frontend/src/app/core/booking/booking.models.ts`

Create TypeScript interfaces matching the API contract from `docs/api/04-officer-booking-api.yaml`:
- `LocationType`: 'BRANCH' | 'ATM' | 'PARTNER_OFFICE'
- `ProductCategory`: 'HOME' | 'PERSONAL' | 'BUSINESS' | 'VEHICLE' | 'EDUCATION'
- `ConsultationMode`: 'VIDEO' | 'BRANCH_VISIT'
- `BookingStatus`: 'CONFIRMED' | 'CANCELLED' | 'COMPLETED'
- `Branch`: branchId, name, locationType, address, pinCode, latitude, longitude, distanceKm, workingHours, services
- `Officer`: officerId, name, role, specializations, branchId, branchName, email, phone, availableSlots
- `CreateBookingRequest`: profileId, officerId, applicationId?, mode, slotStart, topic?
- `Booking`: bookingId, profileId, officerId, applicationId?, mode, slotStart, status, meetingLink?, branchId?, topic
- Label constants for enums (similar to LOAN_CATEGORY_LABELS pattern)

### T2: Create booking API service
**Status**: Blocked (waiting on T1)  
**Depends on**: T1  
**Priority**: High  
**Files**: `frontend/src/app/core/booking/booking-api.service.ts`

Create Angular service with HttpClient to call the booking APIs:
- `searchBranches(params: { pinCode?: string; latitude?: number; longitude?: number; radiusKm?: number; locationType?: LocationType }): Observable<Branch[]>`
- `listOfficers(params: { productCategory?: ProductCategory; branchId?: string }): Observable<Officer[]>`
- `createBooking(request: CreateBookingRequest): Observable<Booking>`

Use `API_BASE_URL` token and rely on `apiKeyInterceptor` for x-api-key header (same pattern as LoanApiService).

### T3: Create branch search component
**Status**: Blocked (waiting on T2)  
**Depends on**: T2  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/branch-search.component.ts`

Standalone component with:
- Input field for PIN code (required, pattern validation)
- Optional: latitude/longitude inputs (future enhancement, can be commented out)
- Optional: radius slider (default 10 km)
- Optional: location type filter (BRANCH, ATM, PARTNER_OFFICE)
- Search button (disabled when form invalid or loading)
- Results list showing: branch name, address, distance, working hours, services
- Select button for each branch (emits selected branch to parent)
- Loading state during search
- Empty state: "No branches found within radius"
- Error state: "Unable to search branches. Please try again."
- Form validation: PIN code required (6 digits) OR coordinates required

### T4: Create officer selection component
**Status**: Blocked (waiting on T2)  
**Depends on**: T2  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/officer-selection.component.ts`

Standalone component with:
- Input: `@Input() branchId: string | null` (from selected branch)
- Input: `@Input() productCategory: ProductCategory | null` (from loan application or manual selection)
- Product category dropdown (HOME, PERSONAL, BUSINESS, VEHICLE, EDUCATION)
- Officer cards showing: name, role, specializations, branch name, contact details
- Available slots list (date-time buttons)
- Select button for officer + slot combination (emits to parent)
- Loading state during officer list load
- Empty state: "No officers available at this branch" or "No officers found for selected product category"
- Error state: "Unable to load officers. Please try again."
- Automatically fetch officers when branchId or productCategory changes

### T5: Create booking form component
**Status**: Blocked (waiting on T2, T4)  
**Depends on**: T2, T4  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/booking-form.component.ts`

Standalone component with:
- Input: `@Input() officer: Officer | null`
- Input: `@Input() selectedSlot: string | null` (ISO 8601 date-time)
- Input: `@Input() profileId: string`
- Input: `@Input() applicationId: string | null` (optional)
- Display officer summary (name, branch, specializations)
- Display selected slot (formatted date-time)
- Consultation mode radio buttons: VIDEO or BRANCH_VISIT
- Topic text area (optional, max 500 chars)
- Confirm booking button (disabled when form invalid or loading)
- Loading state during booking creation
- Success state: redirect to confirmation
- Error state: 
  - 409 SLOT_UNAVAILABLE: "This slot is no longer available. Please select another slot." + emit event to refresh officer slots
  - 400 BAD_REQUEST: display error message
  - 401 UNAUTHORIZED: redirect to login
  - Network error: "Unable to create booking. Please try again."
- Form validation: mode required, topic ≤500 chars

### T6: Create booking confirmation component
**Status**: Blocked (waiting on T2)  
**Depends on**: T2  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/booking-confirmation.component.ts`

Standalone component with:
- Input: `@Input() booking: Booking`
- Display booking details:
  - Booking ID (copy to clipboard button)
  - Officer name and contact
  - Consultation mode (VIDEO or BRANCH_VISIT)
  - Date and time (formatted)
  - Status badge (CONFIRMED, CANCELLED, COMPLETED)
  - For VIDEO: meeting link (prominent button)
  - For BRANCH_VISIT: branch address, working hours, map link (future)
  - Topic (if provided)
- Action buttons:
  - "Back to home" button
  - "View my applications" button (navigate to loan journey or applications list)
  - Future: "Add to calendar" button
  - Future: "Cancel booking" button
- Success alert: "Your consultation is confirmed!"
- Note: Booking ID is retained in component for future feedback flow integration

### T7: Create officer booking container component
**Status**: Blocked (waiting on T3, T4, T5, T6)  
**Depends on**: T3, T4, T5, T6  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/officer-booking.component.ts`

Standalone container component that orchestrates the booking flow:
- Multi-step form with stepper UI (similar to loan-journey.component.ts pattern)
- Steps:
  1. Branch Search (uses branch-search.component)
  2. Officer Selection (uses officer-selection.component)
  3. Booking Details (uses booking-form.component)
  4. Confirmation (uses booking-confirmation.component)
- State management:
  - selectedBranch: Branch | null
  - selectedOfficer: Officer | null
  - selectedSlot: string | null
  - booking: Booking | null
  - currentStep: 1 | 2 | 3 | 4
- Navigation: Next/Back buttons, stepper click navigation
- Data flow: pass profileId from AuthService, optional applicationId from route params or loan journey context
- Responsive layout with Bootstrap 5.3
- Site header and footer integration

### T8: Add officer booking route and navigation
**Status**: Blocked (waiting on T7)  
**Depends on**: T7  
**Priority**: High  
**Files**: 
- `frontend/src/app/app.routes.ts`
- `frontend/src/app/features/home/home.component.ts`

Add route:
- Path: 'book-consultation'
- Component: OfficerBookingComponent
- Guard: authGuard
- Title: 'Book Consultation | Loan360 AI'
- Optional query param: applicationId (to link booking to loan application)

Add navigation link in home component:
- "Book a consultation" card or button
- Description: "Connect with a loan officer for personalized guidance"

### T9: Integrate with loan journey completion
**Status**: Blocked (waiting on T8)  
**Depends on**: T8  
**Priority**: Medium  
**Files**: `frontend/src/app/features/loan-journey/documents-step.component.ts`

Add optional navigation to officer booking after documents step completion:
- When all documents are uploaded and pending items are empty
- Display success message: "Your application is complete!"
- Add button: "Book a consultation to discuss your application" 
- Navigate to /book-consultation with query param: ?applicationId=<applicationId>
- Alternative: "Back to home" button

### T10: Create branch search component tests
**Status**: Blocked (waiting on T3)  
**Depends on**: T3  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/branch-search.component.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - Valid PIN code search returns branches sorted by distance
  - Branch selection emits selected branch
  - Form validation passes for valid PIN code
- **Negative**: 
  - Empty PIN code blocks search
  - Invalid PIN code format shows validation error
  - 400 BAD_REQUEST shows error message
  - 401 UNAUTHORIZED redirects to login
- **Edge cases**: 
  - Empty results shows "No branches found" message
  - Network error shows retry message
  - Loading state disables search button
  - Multiple rapid searches (debounce or disable)
- Target: ≥80% branch coverage

### T11: Create officer selection component tests
**Status**: Blocked (waiting on T4)  
**Depends on**: T4  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/officer-selection.component.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - Officers list loads when branchId provided
  - Product category filter updates officer list
  - Officer + slot selection emits to parent
  - Available slots displayed as buttons
- **Negative**: 
  - No branchId shows prompt to select branch
  - 401 UNAUTHORIZED redirects to login
- **Edge cases**: 
  - Empty results shows "No officers available" message
  - Network error shows retry message
  - Loading state shows spinner
  - Product category change reloads officers
- Target: ≥80% branch coverage

### T12: Create booking form component tests
**Status**: Blocked (waiting on T5)  
**Depends on**: T5  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/booking-form.component.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - Valid booking creation succeeds
  - VIDEO mode booking displays meeting link on confirmation
  - BRANCH_VISIT mode booking displays branch details
  - Optional topic field accepts text
- **Negative**: 
  - No mode selected blocks submission
  - 409 SLOT_UNAVAILABLE shows error and emits refresh event
  - 400 BAD_REQUEST shows error message
  - 401 UNAUTHORIZED redirects to login
- **Edge cases**: 
  - Topic exceeds 500 chars shows validation error
  - Loading state disables confirm button
  - Network error shows retry message
  - Double-click protection (button disabled during request)
- Target: ≥80% branch coverage

### T13: Create booking confirmation component tests
**Status**: Blocked (waiting on T6)  
**Depends on**: T6  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/booking-confirmation.component.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - VIDEO booking displays meeting link
  - BRANCH_VISIT booking displays branch address
  - Booking ID displayed with copy button
  - Navigation buttons work
- **Negative**: N/A (display-only component)
- **Edge cases**: 
  - Different booking statuses render correctly
  - Optional topic field displayed when present
  - Copy to clipboard functionality
- Target: ≥80% branch coverage

### T14: Create officer booking container component tests
**Status**: Blocked (waiting on T7)  
**Depends on**: T7  
**Priority**: High  
**Files**: `frontend/src/app/features/officer-booking/officer-booking.component.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - Stepper navigation works (forward/back)
  - Data flows between steps correctly
  - ProfileId retrieved from AuthService
  - ApplicationId passed from route params
  - Complete flow from branch search to confirmation
- **Negative**: 
  - Cannot navigate to next step without completing current step
  - Unauthenticated user redirected by guard
- **Edge cases**: 
  - Start over resets all state
  - Browser back/forward navigation
  - Direct URL access to specific step (should start at step 1)
- Target: ≥80% branch coverage

### T15: Create booking API service tests
**Status**: Blocked (waiting on T2)  
**Depends on**: T2  
**Priority**: High  
**Files**: `frontend/src/app/core/booking/booking-api.service.spec.ts`

Comprehensive tests covering:
- **Positive**: 
  - searchBranches constructs correct URL and params
  - listOfficers constructs correct URL and params
  - createBooking sends correct request body
  - x-api-key header added by interceptor
- **Negative**: 
  - API errors handled correctly
- **Edge cases**: 
  - Optional params omitted from query string
  - Empty responses handled
- Target: ≥80% branch coverage

### T16: Validate acceptance criteria
**Status**: Blocked (waiting on T10, T11, T12, T13, T14, T15)  
**Depends on**: T10, T11, T12, T13, T14, T15  
**Priority**: High  
**Files**: Manual verification

Verify each acceptance criterion:
1. AC-1: Branch search validates PIN code or coordinates required, calls GET /branches, displays results sorted by distance
2. AC-2: Officer listing filters by product category and branchId, displays officers with slots
3. AC-3: Booking submission calls POST /bookings with all required fields (profileId, officerId, mode, slotStart, optional applicationId and topic)
4. AC-4: Booking confirmation displays booking ID, slot, status, meeting link (VIDEO) or branch details (BRANCH_VISIT), stores booking ID
5. AC-5: 409 SLOT_UNAVAILABLE shows error and refreshes slots
6. AC-6: Empty states and 400 errors display appropriate messages, booking ID retained for feedback flow

Document verification results.

### T17: Final validation and coverage check
**Status**: Blocked (waiting on T16)  
**Depends on**: T16  
**Priority**: High  
**Files**: All implementation and test files

Run final validation:
1. `npm run build` - must pass with no errors
2. `npx ng test --watch=false --browsers=ChromeHeadless --code-coverage`
   - All tests pass
   - Statement coverage ≥80%
   - Branch coverage ≥80%
   - Function coverage ≥80%
   - Line coverage ≥80%
3. Manual smoke test: complete booking flow end-to-end
4. Verify error scenarios: 409 SLOT_UNAVAILABLE, 400, 401, empty states
5. Verify UI styling matches Bootstrap 5.3 conventions
6. Commit changes with message: "Implement officer booking and consultation feature (act 7)"

## Dependency Notes

- **T1 → T2**: API service needs model interfaces to define request/response types
- **T2 → T3, T4, T5, T6**: All components need the API service to fetch data or submit bookings
- **T3, T4, T5, T6 → T7**: Container component orchestrates all step components
- **T4 → T5**: Booking form needs officer selection data to display officer summary
- **T7 → T8**: Route needs container component to be functional
- **T8 → T9**: Loan journey integration needs route to be established
- **T3, T4, T5, T6, T7 → T10, T11, T12, T13, T14**: Tests created after implementation
- **T2 → T15**: Service tests created after service implementation
- **T10-T15 → T16**: Acceptance criteria validated after all tests pass
- **T16 → T17**: Final validation after acceptance criteria confirmed

## Blocked Tasks

None. All tasks are in the dependency chain. Frontend feature uses existing backend APIs from `docs/api/04-officer-booking-api.yaml`.

**Note**: This is a frontend-only implementation. The backend APIs (GET /branches, GET /officers, POST /bookings) already exist in the API contract and are implemented. No backend tasks are required or planned.

## Coverage Target

**Target**: ≥80% for statements, branches, functions, and lines (per project quality gate)

## Definition of Done

- All 17 tasks completed
- Frontend feature fully implemented with:
  - Booking models and types
  - Booking API service
  - Branch search component
  - Officer selection component
  - Booking form component
  - Booking confirmation component
  - Officer booking container component with stepper
  - Route and navigation integration
  - Loan journey integration (optional consultation booking after documents)
- All components have comprehensive tests (positive, negative, edge cases)
- Test coverage ≥80% (statements, branches, functions, lines)
- All 6 acceptance criteria validated
- `npm run build` passes
- `npx ng test --watch=false --browsers=ChromeHeadless --code-coverage` passes
- Manual smoke test completed
- Changes committed to feature branch

## Notes

- API contracts: `docs/api/04-officer-booking-api.yaml`, `docs/api/05-auth-api.yaml`
- Base URL: http://localhost:8080/api/v1 (via API_BASE_URL token)
- Auth: x-api-key header added by apiKeyInterceptor
- ProfileId: Retrieved from AuthService session
- ApplicationId: Optional, passed from loan journey context or route params
- UI patterns: Follow existing Bootstrap 5.3 and Angular 18 patterns from loan-journey components
- Component style: Standalone components with signals, @if/@for control flow
- Stepper pattern: Similar to loan-journey.component.ts with JOURNEY_STEPS
- Error handling: Follow api-error-message.ts pattern for consistent error display
- Future enhancements: Geolocation for coordinates, map visualization, calendar integration, booking cancellation, feedback flow integration

# Implementation Plan: Final Document Upload and Application Submission (Flow Act 6)

## Overview
Implement the final step of the loan application journey (act 6) where a customer uploads their last required document and submits a DRAFT application for bank review. This is a **frontend-only feature** that calls existing backend APIs.

---

## Task Table

| ID | Title | Area | Priority | Depends On | Status |
|----|-------|------|----------|------------|--------|
| T-01 | Add submitApplication method to LoanApiService | frontend/src/app/core/loan | High | - | Ready |
| T-02 | Create submission step component with document status display | frontend/src/app/features/loan-journey | High | T-01 | Blocked (waiting on T-01) |
| T-03 | Implement application submission with conflict handling | frontend/src/app/features/loan-journey | High | T-01, T-02 | Blocked (waiting on T-01, T-02) |
| T-04 | Add duplicate submission prevention | frontend/src/app/features/loan-journey | High | T-03 | Blocked (waiting on T-03) |
| T-05 | Create tracking view component and route | frontend/src/app/features/tracking | High | - | Ready |
| T-06 | Implement navigation to tracking view after successful submission | frontend/src/app/features/loan-journey | High | T-03, T-05 | Blocked (waiting on T-03, T-05) |
| T-07 | Update loan journey store for submission step | frontend/src/app/features/loan-journey | Medium | T-02 | Blocked (waiting on T-02) |
| T-08 | Add step 5 (Submit) to loan journey stepper | frontend/src/app/features/loan-journey | Medium | T-02, T-07 | Blocked (waiting on T-02, T-07) |
| T-09 | Write unit tests for submitApplication API method | frontend/src/app/core/loan | High | T-01 | Blocked (waiting on T-01) |
| T-10 | Write unit tests for submission step component | frontend/src/app/features/loan-journey | High | T-02, T-03, T-04 | Blocked (waiting on T-02, T-03, T-04) |
| T-11 | Write integration tests for submission flow | frontend/src/app/features/loan-journey | High | T-08 | Blocked (waiting on T-08) |
| T-12 | Verify build passes and coverage ≥80% | frontend | High | T-09, T-10, T-11 | Blocked (waiting on T-09, T-10, T-11) |

---

## Dependency Notes

### Why T-02 depends on T-01
The submission step component needs the `submitApplication` method from the API service to call POST /loan-applications/{applicationId}/submit.

### Why T-03 depends on T-01 and T-02
Application submission logic (calling the submit API and handling 409 conflicts) must be implemented in the component created in T-02, using the API method from T-01.

### Why T-04 depends on T-03
Duplicate submission prevention builds on the basic submission logic from T-03 by adding button disable state and request-in-flight tracking.

### Why T-06 depends on T-03 and T-05
Navigation to tracking view can only be implemented once both the tracking view exists (T-05) and the submission success path is implemented (T-03).

### Why T-07 depends on T-02
The store update to track submission state (whether application is submitted) depends on the submission step component structure from T-02.

### Why T-08 depends on T-02 and T-07
Adding step 5 to the stepper requires the component (T-02) and the store logic (T-07) to manage navigation to and completion of that step.

### Why T-09 depends on T-01
Unit tests for the submitApplication method can only be written after the method exists.

### Why T-10 depends on T-02, T-03, and T-04
Component tests require the component structure (T-02), submission logic (T-03), and duplicate prevention (T-04) to be in place.

### Why T-11 depends on T-08
Integration tests for the full submission flow require the journey to include the submission step (T-08).

### Why T-12 depends on T-09, T-10, and T-11
Final verification can only happen once all test suites are complete.

---

## Blocked Tasks

**None currently blocked on backend work.** All required APIs exist in the backend:
- GET /loan-applications/{applicationId}/status (implemented)
- POST /loan-applications/{applicationId}/documents (implemented)
- POST /loan-applications/{applicationId}/submit (implemented)

All tasks are either Ready or blocked only on other frontend tasks.

---

## Implementation Details by Task

### T-01: Add submitApplication method to LoanApiService
**File**: `frontend/src/app/core/loan/loan-api.service.ts`
- Add method: `submitApplication(applicationId: string): Observable<LoanApplication>`
- Calls POST /loan-applications/{applicationId}/submit
- Returns updated LoanApplication with status = SUBMITTED

### T-02: Create submission step component with document status display
**File**: `frontend/src/app/features/loan-journey/submit-step.component.ts`
- Display pending documents from GET /loan-applications/{applicationId}/status (FR-1, AC-2)
- Show "ready to submit" state when pendingItems.length === 0
- Show warning when documents are still missing
- Reuse document upload component pattern from documents-step.component.ts if needed (Q-5)
- Bootstrap 5.3 styling for consistency (NFR-2)

### T-03: Implement application submission with conflict handling
**File**: `frontend/src/app/features/loan-journey/submit-step.component.ts`
- Submit button calls submitApplication API (FR-3, AC-1)
- Handle 200 success: show SUBMITTED status
- Handle 409 DOCUMENTS_MISSING: display error, list missing documents, show navigation back to documents step (FR-4, AC-3)
- Handle 409 APPLICATION_NOT_DRAFT: display error, refresh application status (FR-5, AC-4)
- Clear loading state feedback (NFR-2)

### T-04: Add duplicate submission prevention
**File**: `frontend/src/app/features/loan-journey/submit-step.component.ts`
- Disable Submit button during API request (FR-6, AC-5)
- Use signal to track submitting state
- Prevent multiple rapid clicks

### T-05: Create tracking view component and route
**Files**: 
- `frontend/src/app/features/tracking/tracking.component.ts`
- `frontend/src/app/app.routes.ts`
- Display application status after submission (flow act 9)
- Route path TBD (Q-1) - suggest `/tracking/:applicationId`
- Show status, pending items, next steps from status API

### T-06: Implement navigation to tracking view after successful submission
**File**: `frontend/src/app/features/loan-journey/submit-step.component.ts`
- After successful submission (200 response), navigate to tracking view (FR-7, AC-6)
- Use Angular Router to navigate to route created in T-05
- Include applicationId in route parameters

### T-07: Update loan journey store for submission step
**File**: `frontend/src/app/features/loan-journey/loan-journey.store.ts`
- Extend JourneyStep type to include step 5
- Update JOURNEY_STEPS array to include { step: 5, label: 'Submit', hint: 'Final submission' }
- Update reachableStep computed to allow step 5 when documents are complete
- Update isComplete logic for step 4 and add logic for step 5

### T-08: Add step 5 (Submit) to loan journey stepper
**Files**:
- `frontend/src/app/features/loan-journey/loan-journey.component.ts`
- `frontend/src/app/features/loan-journey/loan-journey.component.ts` (template)
- Import SubmitStepComponent
- Add @case (5) in template switch to render SubmitStepComponent
- Stepper automatically updates via store changes from T-07

### T-09: Write unit tests for submitApplication API method
**File**: `frontend/src/app/core/loan/loan-api.service.spec.ts`
- Test successful submission (200)
- Test 409 DOCUMENTS_MISSING
- Test 409 APPLICATION_NOT_DRAFT
- Test 404 NOT_FOUND
- Verify correct endpoint and HTTP method

### T-10: Write unit tests for submission step component
**File**: `frontend/src/app/features/loan-journey/submit-step.component.spec.ts`
- Test pending documents display
- Test submit action with success
- Test 409 DOCUMENTS_MISSING handling and error display
- Test 409 APPLICATION_NOT_DRAFT handling
- Test duplicate submission prevention (button disabled during request)
- Test navigation to tracking view on success
- Achieve ≥80% coverage (NFR-3)

### T-11: Write integration tests for submission flow
**File**: `frontend/src/app/features/loan-journey/loan-journey.component.spec.ts`
- Test navigation from documents step to submit step
- Test full journey flow including submission
- Test stepper state updates
- Verify step 5 completion logic

### T-12: Verify build passes and coverage ≥80%
- Run `npm run build` - must pass (NFR-4)
- Run test suite - must achieve ≥80% coverage (NFR-3)
- Fix any failing tests or coverage gaps
- Document any known limitations for PR description

---

## Open Questions Resolution Plan

**Q-1**: Exact route/path for tracking view (flow act 9)
- **Resolution**: Implement as `/tracking/:applicationId` in T-05

**Q-2**: Pending documents display format (inline warning/info box vs modal)
- **Resolution**: Use inline alert box (Bootstrap alert component) in T-02, consistent with documents-step.component.ts pattern

**Q-3**: "Way back to upload step" implementation (navigation button, breadcrumb, or inline upload)
- **Resolution**: Use journey stepper navigation (call `store.goTo(4)` to return to documents step) in T-03

**Q-4**: Confirmation message after submission
- **Resolution**: Show success alert with SUBMITTED status before navigation in T-03

**Q-5**: Reuse existing upload component from act 4 or create new simplified component
- **Resolution**: Create new simplified component in T-02; submit step focuses on status display and submission, not upload

**Q-6**: UI distinction between "ready to submit" vs "still missing documents"
- **Resolution**: Use Bootstrap success alert when pendingItems.length === 0, warning alert otherwise, in T-02

---

## Acceptance Criteria Mapping

- **AC-1**: Submit action calls POST /loan-applications/{applicationId}/submit; on success shows SUBMITTED status → T-03
- **AC-2**: Pending items from status API shown beside Submit → T-02
- **AC-3**: 409 DOCUMENTS_MISSING shows message and missing documents with way back to upload → T-03
- **AC-4**: 409 APPLICATION_NOT_DRAFT shows message and refreshes status → T-03
- **AC-5**: Submit disabled during request, no duplicate submissions → T-04
- **AC-6**: After successful submit, navigate to tracking view → T-06

---

## Notes

- All required backend APIs are already implemented and documented in `docs/api/02-loan-application-api.yaml` and `docs/api/03-notification-status-api.yaml`
- This plan extends the existing 4-step loan journey to include a 5th step for final submission
- The tracking view (act 9) is scaffolded in this plan but may require additional work beyond this feature's scope
- Branch from `frontend-impl-base` per NFR-5
- Use Bootstrap 5.3 styling throughout per NFR-2

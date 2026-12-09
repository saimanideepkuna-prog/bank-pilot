# Implementation Plan: Complete KAN-14 to KAN-17 Testing & Acceptance Criteria

**Branch**: `feature/frontend-02-loan-application`  
**Base Branch**: `frontend-impl-base`  
**Area**: frontend

## Overview

Complete the testing and acceptance criteria validation for the loan journey frontend stories (KAN-14 through KAN-17). All components are implemented but missing test coverage. Current branch coverage is 76.37%, below the 80% requirement.

## Requirements Summary

### KAN-14: Onboard - Sign up, sign in, customer profile (Act 1)
- Sign-up with validation (name, email, phone, username ≥4, password 8-72 bytes)
- Sign-in with credentials
- Profile view (name, email, phone, profile type, tier)
- MFA demo step (client-side)
- API key in x-api-key header for authenticated calls
- Error handling: 400 (bad input), 401 (invalid credentials), 409 (username taken)
- Bank employee without profile sees clear message

### KAN-15: Get Guidance - Describe need, see suggested loan (Act 2)
- Input: need description (required, ≤2000 chars), optional monthly income and amount
- Output: suggested product, required documents, eligibility, estimated offer, reasons
- Loading state during request
- Form validation (empty description, non-positive numbers blocked)
- Error handling: 400 (server validation), network failures
- Not-eligible result shown clearly with reasons
- Product carries forward to next step

### KAN-16: Apply - Create draft loan application (Act 3)
- Pre-filled from guidance: product, amount, tenure, purpose
- Amount validation: positive, within product min/max range
- Tenure: whole positive number of months
- Purpose: optional, ≤255 chars
- Result: DRAFT application with ID and required documents
- Error handling: 400 (validation), 404 (profile/product not found)
- Double-click protection

### KAN-17: Documents - Upload documents, see validation (Act 4)
- Lists required documents with state: not uploaded or validation status
- Upload with documentType and file (multipart form data)
- File validation: required, ≤10 MB
- Status refresh after each upload: pending, valid, invalid, needs review
- Shows issues for flagged documents, pending items
- Error handling: 400 (bad request), 404 (application not found), 413 (file too large)
- Disabled button while request runs

## Tasks

### Task 1: Create onboard-step.component.spec.ts [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: None  
**Files**: `frontend/src/app/features/loan-journey/onboard-step.component.spec.ts`

Create comprehensive tests for OnboardStepComponent covering:
- **Positive**: Profile loads successfully, displays all fields, continue button navigates
- **Negative**: 401 ends session, 404 shows error, network failure shows retry
- **Edge cases**: Bank employee without profile sees message, loading state, retry after error
- Target: ≥80% branch coverage for this component

### Task 2: Create guidance-step.component.spec.ts [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: None  
**Files**: `frontend/src/app/features/loan-journey/guidance-step.component.spec.ts`

Create comprehensive tests for GuidanceStepComponent covering:
- **Positive**: Valid submission, result display (product, documents, eligibility, offer, reasons), product carries forward
- **Negative**: Empty description blocked, non-positive income/amount blocked, 400 error shown
- **Edge cases**: Not-eligible result, network failure, loading state, edit and resubmit
- Target: ≥80% branch coverage for this component

### Task 3: Create loan-journey.component.spec.ts [Area: frontend] [Priority: Medium]
**Status**: Not Started  
**Depends on**: None  
**Files**: `frontend/src/app/features/loan-journey/loan-journey.component.spec.ts`

Create tests for LoanJourneyComponent covering:
- **Positive**: Renders correctly, stepper shows current step, navigation between steps
- **Negative**: N/A (wrapper component)
- **Edge cases**: Start over resets journey, sign out navigates away, back to home link
- Target: ≥80% branch coverage for this component

### Task 4: Create home.component.spec.ts [Area: frontend] [Priority: Medium]
**Status**: Not Started  
**Depends on**: None  
**Files**: `frontend/src/app/features/home/home.component.spec.ts`

Create tests for HomeComponent covering:
- **Positive**: Renders authenticated landing page, navigation to loan journey works
- **Negative**: N/A
- **Edge cases**: Sign out works, displays user info correctly
- Target: ≥80% branch coverage for this component

### Task 5: Increase branch coverage in existing specs [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 1, 2, 3, 4  
**Files**: 
- `frontend/src/app/features/signup/signup.component.spec.ts`
- `frontend/src/app/features/login/login.component.spec.ts`
- `frontend/src/app/features/loan-journey/apply-step.component.spec.ts`
- `frontend/src/app/features/loan-journey/documents-step.component.spec.ts`

Review coverage report and add missing test cases to reach ≥80% branch coverage:
- Identify uncovered branches in coverage report
- Add tests for error paths, edge cases, conditional branches
- Focus on user type changes in signup, error messages, loading states
- Target: Overall branch coverage ≥80%

### Task 6: Validate acceptance criteria for KAN-14 [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 1, 5  
**Files**: Manual verification

Verify each acceptance criterion:
1. ✓ Sign-up validation (username ≥4, password 8-72 bytes, userType CUSTOMER)
2. ✓ Invalid input caught on form, 400 message shown
3. ✓ 409 USERNAME_TAKEN shows clear message
4. ✓ Sign-in with valid credentials, 401 INVALID_CREDENTIALS shows error
5. ✓ x-api-key header on all authenticated calls, 401 ends session
6. ✓ Authenticated pages blocked without session, sign-out clears session
7. ✓ Bank employee without profile sees clear message
8. ✓ MFA demo step required before session starts

### Task 7: Validate acceptance criteria for KAN-15 [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 2, 5  
**Files**: Manual verification

Verify each acceptance criterion:
1. ✓ Need description (required, ≤2000 chars), optional income/amount (positive, rupees)
2. ✓ Result shows product, documents, eligibility, offer, reasons
3. ✓ Not-eligible shown clearly with reasons, can edit and reanalyze
4. ✓ Empty description, non-positive number blocked, 400 message shown
5. ✓ Loading state, button disabled, network failure shows retry
6. ✓ Suggested product carries forward to next step

### Task 8: Validate acceptance criteria for KAN-16 [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 5  
**Files**: Manual verification

Verify each acceptance criterion:
1. ✓ Pre-filled from guidance: product, amount, tenure, purpose
2. ✓ Amount validation: positive, within product min/max, shown before submit
3. ✓ Valid submit creates DRAFT with ID, documents, clear note
4. ✓ 400 and 404 show messages on form
5. ✓ Double-click protection, cannot continue without application

### Task 9: Validate acceptance criteria for KAN-17 [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 5  
**Files**: Manual verification

Verify each acceptance criterion:
1. ✓ Lists required documents with state
2. ✓ File validation: required, ≤10 MB, multipart with documentType and file
3. ✓ Status refreshes after upload: validation status, issues, pending items
4. ✓ 400, 404, 413 show clear messages, page keeps other uploads
5. ✓ Upload button disabled while request runs

### Task 10: Final validation and commit [Area: frontend] [Priority: High]
**Status**: Not Started  
**Depends on**: Task 5, 6, 7, 8, 9  
**Files**: All test files

Run final validation:
1. `npm run build` - must pass with no errors
2. `npx ng test --watch=false --browsers=ChromeHeadless --code-coverage`
   - All tests pass
   - Statement coverage ≥80%
   - Branch coverage ≥80%
   - Line coverage ≥80%
3. Commit changes with message: "Complete testing and acceptance criteria for KAN-14 to KAN-17"

## Coverage Target

**Current**: 88.2% statements, **76.37% branches**, 87.5% functions, 90.37% lines  
**Target**: ≥80% for statements, **branches**, functions, and lines

## Definition of Done

- ✅ All 4 missing test files created with positive, negative, edge cases
- ✅ Branch coverage ≥80% (currently 76.37%)
- ✅ All acceptance criteria validated for KAN-14, KAN-15, KAN-16, KAN-17
- ✅ `npm run build` passes
- ✅ `npx ng test --watch=false --browsers=ChromeHeadless --code-coverage` passes
- ✅ Changes committed to `feature/frontend-02-loan-application`

## Notes

- API contracts: `docs/api/05-auth-api.yaml`, `docs/api/01-customer-profile-api.yaml`, `docs/api/02-loan-application-api.yaml`
- Journey flow: `docs/flow.md` acts 1-4
- UI reference: `docs/loan-application.html`
- Bootstrap 5.3 styling conventions
- Angular 18 with signals, standalone components, @if/@for control flow

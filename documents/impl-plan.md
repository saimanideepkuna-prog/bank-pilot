# Implementation Plan: KAN-6 Backend: Loan Application API (docs/api/02-loan-application-api.yaml)

Branch: `feature/KAN-6-loan-app-api` (from `feature/backend-impl`). Module: `backend/bankpilot-app` (base package `com.bankpilot`, new package `com.bankpilot.loan`). Build and test from `backend/` with `mvn -B verify` (JaCoCo line and branch >= 80%, `com/bankpilot/config/**` excluded).

Sources: requirements brief KAN-6 (FR-1 to FR-7, NFRs), [docs/api/02-loan-application-api.yaml](../docs/api/02-loan-application-api.yaml) (authoritative), [docs/flow.md](../docs/flow.md), Confluence "BankPilot - Requirements, Agreed Flow and API Contracts" (space kata, https://mndeep14.atlassian.net/wiki/spaces/kata/pages/131081), `.claude/rules/spring-boot-conventions.md`, `.claude/rules/testing-standards.md`, `.claude/rules/delivery-workflow.md`.

Scope boundary: GET .../status and PUT .../priority are KAN-7 (contract 03) and are out of scope. No MFA, staff review UI or scheduler.

## Repository State (verified)

- Scaffolding exists (`backend/pom.xml` Spring Boot 3.5.16 / Spring 6.2, springdoc 2.8.17, JaCoCo gate). No scaffolding task needed. `spring-boot-starter-web` already brings multipart support.
- `com.bankpilot.loan` does not exist yet.
- KAN-5 is delivered in `profile/`: `ProfileController`, `ProfileService` (interface) with `getProfile(UUID)` returning `ProfileResponse`, `linkDisbursedLoan(UUID profileId, UUID applicationId, String loanAccountNumber)`, `listLinkedProducts`, and `ProfileNotFoundException` (message "Profile not found"). `ProfileServiceImpl` is class-level `@Transactional`, so a call from a loan `@Transactional` method joins the same transaction. No profile change is needed in KAN-6.
- `ApiKeyAuthFilter` is deny-by-default (public only: POST `/auth/signup`, `/auth/login`, swagger and api-docs). All five loan endpoints are protected with no new auth code.
- `GlobalExceptionHandler` (extends `ResponseEntityExceptionHandler`) already has: `AuthException`, `ProfileNotFoundException` -> 404 `NOT_FOUND`, validation -> 400 (first sorted message), unreadable body -> 400 "Malformed request body", type mismatch -> 400 "<param> is invalid" (covers non-UUID path variable and invalid `?category=`), and a generic 500. `handleExceptionInternal` converts every other Spring exception into `{code: <HTTP status name>, message: <reason phrase>}`. Consequences for KAN-6:
  - Loan exceptions (application/product not found, DOCUMENTS_MISSING, not-DRAFT) need new handlers in this same class.
  - `MissingServletRequestPartException` (missing `file` / `documentType`) already returns 400 `BAD_REQUEST` with the generic message "Bad Request". A clearer message is optional.
  - `MaxUploadSizeExceededException` is an `ErrorResponse` in Spring 6.2 (413). Verify by test whether the inherited handler returns `{code: PAYLOAD_TOO_LARGE, message}`; add an explicit override only if it does not. The brief accepts 400 or 413, never 500.
- `OpenApiConfig` defines `API_KEY_SCHEME = "ApiKeyAuth"` and a global security requirement. Controllers use `security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)` as `ProfileController` does. `application.yml` has no multipart settings yet (Spring default is 1MB file and 10MB request).
- `src/test/java/com/bankpilot/auth/security/ContractStubController` still stubs the five contract 02 paths. They duplicate the real loan endpoints and would cause ambiguous-mapping failures in every `@SpringBootTest`. `ContractEndpointsEnforcementTest` already has `realProfileEndpoints()` and `stubbedEndpoints()` (the KAN-5 pattern to copy).
- Test patterns to mirror: `ProfileControllerTest` (`@WebMvcTest` plus `@MockBean AuthService`, because the filter bean needs it), `ProfileServiceImplTest` (Mockito), `LinkedProductRepositoryTest` / `ProfileRepositoryTest` (`@DataJpaTest`), `ProfileApiIntegrationTest` (`@SpringBootTest` RANDOM_PORT, `TestRestTemplate`, key from `POST /auth/signup`), `GlobalExceptionHandlerTest` (`ThrowingController`), `OpenApiDocumentationTest` (`/v3/api-docs` assertions), `ProfileDtoTest` (validator).
- Convention tension: the rules say no compile-time dependency on another capability's classes. The brief explicitly allows `com.bankpilot.loan` to use only `ProfileService` and `ProfileNotFoundException` from `profile`. Use nothing else from `profile` (no entities, repositories or DTOs except what `ProfileService` signatures force).

## Design Decisions Applied

- Layout: `com.bankpilot.loan.{controller, service, repository, entity, dto, exception}`. Controllers: `LoanProductController`, `LoanNeedController`, `LoanApplicationController` (create, submit, upload). Services (interface + `Impl`): `LoanProductService`, `LoanNeedAnalysisService`, `LoanApplicationService`, `LoanDocumentService`. `DocumentValidator` is an interface with a mock implementation `MockDocumentValidator`.
- Enums in `loan.entity`: `LoanCategory`, `DocumentType`, `ApplicationStatus {DRAFT, SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, DISBURSED}`, `ValidationStatus {PENDING, VALID, INVALID, NEEDS_REVIEW}`, `ApplicationPriority {NORMAL, URGENT}` (stored only, default NORMAL, for KAN-7). `EligibilityLevel` lives in `loan.dto`.
- Entities (never returned from controllers or services):
  - `LoanProduct`: `String productId` as `@Id`; fields as in the YAML; `requiredDocuments` as `@ElementCollection` of `DocumentType` (EAGER, enum STRING).
  - `LoanApplication`: `UUID applicationId` (`GenerationType.UUID`), `UUID profileId` (plain column, no FK or entity link to profile), `String productId`, `BigDecimal requestedAmount`, `int tenureMonths`, `purpose`, `ApplicationStatus status`, `ApplicationPriority priority`, unique nullable `loanAccountNumber`, `requiredDocuments` snapshot (`@ElementCollection`, EAGER), `Instant createdAt` (truncated to micros as `ProfileServiceImpl` does).
  - `LoanDocument`: `UUID documentId` (`GenerationType.UUID`), `UUID applicationId`, `DocumentType documentType`, sanitized `fileName`, `contentType`, `long sizeBytes`, `ValidationStatus validationStatus`, `issues` (`@ElementCollection` list of strings), `Instant uploadedAt`. File bytes are not stored (mock demo; avoids memory and PII risk). Content is never logged.
- Money as `BigDecimal` (scale handled in DTO mapping). `requestedAmount` / `monthlyIncome` use `@Positive` on DTOs where required or present.
- Disbursal (FR-6): `LoanApplicationService.advanceStatus(UUID applicationId)` moves one step along SUBMITTED -> UNDER_REVIEW -> APPROVED -> DISBURSED; plus `rejectApplication(UUID)` from UNDER_REVIEW to REJECTED (the enum has REJECTED; no endpoint). Invalid transitions throw `InvalidStatusTransitionException` (409 `INVALID_STATUS_TRANSITION`). On DISBURSED: generate `LN-<year>-<6 digits>` through an injectable `LoanAccountNumberGenerator` (collision check against the unique column, bounded retry), save, then call `ProfileService.linkDisbursedLoan(...)` in the same `@Transactional` method. If linking throws (for example `ProfileNotFoundException`), the status and number are rolled back. Returns `LoanApplicationResponse`. No HTTP endpoint.
- Mock AI (assumed rules, deterministic, documented in the service Javadoc):
  - Keyword mapping on lower-cased description, first match wins in this order: vehicle/car/bike -> VEHICLE; education/study/tuition/college -> EDUCATION; business/shop/startup -> BUSINESS; house/home purchase/buy a home/flat/apartment -> HOME; renovation/repair/wedding/medical/travel and anything else -> PERSONAL. "home renovation" must map to PERSONAL (renovation is checked before the generic home rule, so the HOME rule must match only purchase phrases).
  - Product choice: the first seeded product of the suggested category (PL-001 for PERSONAL).
  - Eligibility: `monthlyIncome` null or `requestedAmount` null -> MAYBE_ELIGIBLE; income below `minMonthlyIncome` -> NOT_ELIGIBLE; amount outside `[minAmount, maxAmount]` -> NOT_ELIGIBLE if above max, MAYBE if below min; income >= min but below 1.5 x min (borderline) -> MAYBE; otherwise LIKELY_ELIGIBLE.
  - Offer: amount = requested amount clamped to product range (product minAmount when requested is null); rate = `interestRateFrom` for LIKELY, midpoint for MAYBE, `interestRateTo` for NOT; tenure 36; EMI by reducing balance `P*r*(1+r)^n/((1+r)^n-1)`, `r = rate/1200`, rounded to 2 decimals (HALF_UP).
  - Reasons always non-empty: category mapping reason, income-vs-minimum reason ("Monthly income of 85000 exceeds product minimum of 25000." or the below/missing variant), amount-range reason.
  - Analyze never calls `ProfileService` (contract has only 400/401): any valid UUID returns 200.
- Seed data: a `LoanProductSeeder` (`ApplicationRunner`, idempotent: skips when products exist) lives in `loan.service`, not `config`, so JaCoCo counts it and tests cover it. Seeds PL-001 (exact YAML example values), HL-001 (HOME, collateral true), BL-001 (BUSINESS), VL-001 (VEHICLE), EL-001 (EDUCATION). Under `@DataJpaTest` no runner executes, so repository tests insert their own rows.
- Validation (Jakarta, declarative): `AnalyzeNeedRequest`: `@NotNull profileId` ("profileId is mandatory"), `@NotBlank` + `@Size(max=2000)` `description`, `@Positive` optional `monthlyIncome` / `requestedAmount`. `CreateLoanApplicationRequest`: `@NotNull profileId`, `@NotBlank productId`, `@NotNull @Positive requestedAmount`, `@NotNull @Positive tenureMonths`, `@Size(max=255) purpose`. Business range check (amount within product min/max) is in the service and raises a 400 `InvalidLoanRequestException` ("requestedAmount must be between <min> and <max>"). Order: body validation (400) first, then profile lookup (404), then product lookup (404), then amount range (400). Note the profile 404 precedes the product 404 when both are unknown; assumed.
- Upload: controller takes `@PathVariable UUID applicationId`, `@RequestParam DocumentType documentType`, `@RequestParam MultipartFile file`. Empty file -> 400 `BAD_REQUEST` "file is mandatory". Invalid enum -> existing type-mismatch 400. File name sanitized (strip path segments, control characters; fallback `document` when blank; max 255 chars). Duplicates of one type are allowed and upload is allowed in any application state. Upload always yields `PENDING`; `DocumentValidator` is invoked as an extension point whose result is not applied to the upload response (KAN-7 will run validation later and set `VALID/INVALID/NEEDS_REVIEW` plus issues).
- Submit: application not found -> 404; status not DRAFT -> 409 `APPLICATION_NOT_DRAFT` ("Application is not in DRAFT"); else required types with no document of that type (any validation status) -> 409 `DOCUMENTS_MISSING` ("Missing documents - ADDRESS_PROOF, SALARY_SLIP", enum order); else status SUBMITTED. Check order: not found, then not DRAFT, then missing documents (assumed).
- Multipart config in `application.yml`: `spring.servlet.multipart.max-file-size: 10MB`, `max-request-size: 12MB`.
- Logging: never log file content, profile PII or analysis free text.

## 1. Task Table

Ordered by dependency (earliest-doable first). Every task includes its own tests. All tasks are `Done` (verified by `mvn -B verify`). Tasks are intentionally small so each can land in one commit.

| ID | Title | Priority | Depends On | Status | Readiness |
|----|-------|----------|------------|--------|-----------|
| KAN6-T1 | Loan exceptions and `GlobalExceptionHandler` additions (404, 409, 400, multipart size) | High | none | Done | Complete |
| KAN6-T2 | Retire the 5 loan stub mappings and rework enforcement test | High | none | Done | Complete |
| KAN6-T3 | Loan enums, `LoanProduct` entity, repository, idempotent seeder | High | none | Done | Complete |
| KAN6-T4 | `LoanApplication` and `LoanDocument` entities and repositories | High | T3 | Done | Complete |
| KAN6-T5 | Product listing: DTO, `LoanProductService`, `LoanProductController` (FR-1, AC1) | High | T2, T3 | Done | Complete |
| KAN6-T6 | Need analysis: DTOs, mock engine, `LoanNeedController` (FR-2, AC2) | High | T2, T3 | Done | Complete |
| KAN6-T7 | Create application: DTOs, service, `LoanApplicationController.create` (FR-3, AC3, AC4) | High | T1, T2, T3, T4 | Done | Complete |
| KAN6-T8 | Document upload: validator extension point, service, multipart config, endpoint (FR-4, AC5) | High | T1, T2, T4, T7 | Done | Complete |
| KAN6-T9 | Submit application: service and endpoint (FR-5, AC6, AC7) | High | T1, T2, T4, T7, T8 | Done | Complete |
| KAN6-T10 | Disbursal transition and loan account number, linked to profile (FR-6, AC8) | High | T1, T4, T7, T9 | Done | Complete |
| KAN6-T11 | OpenAPI contract-conformance tests for the 5 operations | Medium | T5, T6, T7, T8, T9 | Done | Complete |
| KAN6-T12 | `@SpringBootTest` integration test: full loan journey incl. disbursal and 401s (AC1 to AC9) | High | T5 to T10 | Done | Complete |
| KAN6-T13 | Quality gate: `mvn -B verify`, coverage >= 80%, AC evidence | High | T11, T12 | Done | Complete |

Recommended execution order: T1, T2, T3 (parallel) -> T4, T5, T6 (T5 and T6 only need T2, T3) -> T7 -> T8 -> T9 -> T10 -> T11 and T12 (parallel) -> T13. T7, T8 and T9 share `LoanApplicationController` and `LoanApplicationService`, so they are sequenced to avoid merge conflicts.

### 1.1 Task Details

Paths below are relative to `backend/bankpilot-app/src/main/java/com/bankpilot` (main) and `backend/bankpilot-app/src/test/java/com/bankpilot` (test). AC ids are those in the KAN-6 brief (AC1 to AC9).

---

**KAN6-T1: Loan exceptions and handler additions** (FR-3, FR-4, FR-5 errors; NFR single handler, no stack traces)
- Create in `loan/exception`:
  - `ApplicationNotFoundException` ("Application not found"), `LoanProductNotFoundException` ("Product not found"): both map to 404 `NOT_FOUND`.
  - `DocumentsMissingException(List<DocumentType> missing)` -> 409 `DOCUMENTS_MISSING`, message "Missing documents - ADDRESS_PROOF, SALARY_SLIP".
  - `ApplicationNotDraftException` -> 409 `APPLICATION_NOT_DRAFT`.
  - `InvalidStatusTransitionException` -> 409 `INVALID_STATUS_TRANSITION`.
  - `InvalidLoanRequestException(String message)` -> 400 `BAD_REQUEST`.
  - Use a small common base `LoanException` (status, code, message), mirroring `AuthException`, so the handler needs one method. `DocumentType` and `ApplicationStatus` enums are created in T3; to avoid a dependency, `DocumentsMissingException` takes a pre-formatted `List<String>` of type names.
- Modify `exception/GlobalExceptionHandler.java`: one `@ExceptionHandler(LoanException.class)` (do not add another advice). Add handling for multipart: confirm `MaxUploadSizeExceededException` returns the `{code,message}` shape (413) and `MissingServletRequestPartException` returns 400 `BAD_REQUEST`; override `handleMissingServletRequestPart` to return a message like "<part> is mandatory" (for example "file is mandatory"), and override `handleMaxUploadSizeExceeded` only if the inherited behaviour is not the `ApiError` shape.
- Tests: extend `exception/GlobalExceptionHandlerTest` (add endpoints to `ThrowingController`):
  - each loan exception maps to the right status, code and message (404 x2, 409 x3, 400);
  - missing multipart part gives 400 `BAD_REQUEST` with a field message; oversize upload throws `MaxUploadSizeExceededException` and returns 413 (or 400) with `{code,message}` and no class names;
  - the 500 body stays generic.
- AC mapping: AC4, AC5, AC7 error shapes; NFR error body.

---

**KAN6-T2: Retire the 5 loan stub mappings and rework enforcement** (FR-7, AC9)
- Modify `src/test/.../auth/security/ContractStubController.java`: remove `listLoanProducts`, `analyzeLoanNeeds`, `createApplication`, `submitApplication`, `uploadDocument`. Keep `/status` and `/priority` stubs (KAN-7), notifications, branches, officers, bookings, feedback. Update the class comment (contracts 01 and 02 are real; 03 and 04 stubbed).
- Modify `ContractEndpointsEnforcementTest`: add `realLoanEndpoints()` (the five rows, with the existing `ID` constant) and include it in `contractEndpoints()`; remove the five rows from `stubbedEndpoints()`. Real rows follow the existing `realProfileEndpoints` pattern: 401 without key, 401 with invalid key, 401 with replaced key (and new key is not 401), valid customer key and valid employee key give `status != 401` (400/404/415 are expected because bodies are absent). Parameterise the "real endpoint" tests over both real streams.
- Sequencing: no dependencies, valid before the controllers exist (the key check is a filter) and must land before or with T5 so no ambiguous mapping appears.
- Test expectations: whole file green; no 2xx assertion remains on real endpoints.
- AC mapping: AC9 (all five endpoints reject missing, invalid and rotated keys; employee and customer keys have equal access).

---

**KAN6-T3: Enums, `LoanProduct` persistence and seeder** (FR-1 storage, seed data)
- Create in `loan/entity`: `LoanCategory`, `DocumentType`, `ApplicationStatus`, `ValidationStatus`, `ApplicationPriority`, `LoanProduct` (table `loan_products`, fields and `@ElementCollection requiredDocuments` per Design Decisions).
- Create `loan/repository/LoanProductRepository` (`JpaRepository<LoanProduct, String>`) with `findByCategoryOrderByProductIdAsc(LoanCategory)` and `findAllByOrderByProductIdAsc()`.
- Create `loan/service/LoanProductSeeder` (`ApplicationRunner`, constructor-injected repository, idempotent, PL-001 values exactly as the YAML example; HL-001 collateral true; each other category at least one product; every product has a documented, non-empty `requiredDocuments`).
- Tests:
  - `loan/repository/LoanProductRepositoryTest` (`@DataJpaTest`): save/read by string id; element-collection round-trip keeps the document types; category filter; empty result for a category with no rows; ordering.
  - `loan/service/LoanProductSeederTest` (Mockito): seeds when repository is empty (5 products, all categories present, PL-001 field values); does nothing when products already exist.
- AC mapping: AC1 (seed data), supports AC2, AC3.

---

**KAN6-T4: `LoanApplication` and `LoanDocument` persistence** (FR-3, FR-4, FR-5, FR-6 storage; KAN-7 readiness)
- Create in `loan/entity`: `LoanApplication` (table `loan_applications`, unique constraint on nullable `loanAccountNumber`, `status` default DRAFT, `priority` default NORMAL), `LoanDocument` (table `loan_documents`, `issues` element collection).
- Create `loan/repository/LoanApplicationRepository` (`JpaRepository<LoanApplication, UUID>`, `existsByLoanAccountNumber(String)`) and `LoanDocumentRepository` (`JpaRepository<LoanDocument, UUID>`, `findByApplicationIdOrderByUploadedAtAsc(UUID)`, `existsByApplicationIdAndDocumentType(UUID, DocumentType)` and a query returning the distinct document types present for an application).
- Tests (`@DataJpaTest`): `LoanApplicationRepositoryTest` (save returns generated UUID; required-documents snapshot round-trips; null `loanAccountNumber` allowed for many rows; two rows with the same non-null number violate the unique constraint; priority and status persisted) and `LoanDocumentRepositoryTest` (save/read with generated UUID; duplicates of one type allowed; issues list round-trips; list by application is scoped and ordered; distinct types query; documents of another application are not returned).
- AC mapping: supports AC3, AC5, AC7, AC8.

---

**KAN6-T5: Product listing** (FR-1, AC1)
- Create `loan/dto/LoanProductResponse` (record with the exact YAML field names; `@Schema(name = "LoanProduct")`), `loan/service/LoanProductService` + `LoanProductServiceImpl` (`List<LoanProductResponse> listProducts(LoanCategory category)`; null = all; mapping helper reusable by T6), `loan/controller/LoanProductController` (`@RequestMapping("/loan-products")`, `GET`, `operationId = "listLoanProducts"`, `@Tag("Loan Products")`, `@RequestParam(required = false) LoanCategory category`, `@Operation` plus `@ApiResponse` 200 (array) and 401, `@SecurityRequirement(API_KEY_SCHEME)`).
- Tests:
  - `LoanProductServiceImplTest` (Mockito): all, filtered, empty, field mapping complete including `requiredDocuments`.
  - `LoanProductControllerTest` (`@WebMvcTest`, `@MockBean LoanProductService`, `@MockBean AuthService`): 200 array with all contract fields; `?category=PERSONAL` passes the filter; empty array; each of the five valid category values accepted (boundary of the enum); invalid `?category=FOO` gives 400 `BAD_REQUEST` "category is invalid"; lower-case value gives 400; missing and invalid key give 401 `UNAUTHORIZED` "Missing or invalid API key" with the service never called.
- AC mapping: AC1 (list and filter, 400 invalid category), AC9.

---
**KAN6-T6: Need analysis** (FR-2, AC2)
- Create in `loan/dto`: `AnalyzeNeedRequest` (validation per Design Decisions), `EligibilityLevel` enum, `EstimatedOffer` (`amount`, `interestRate`, `tenureMonths` int, `emi`), `NeedAnalysisResponse` (`@Schema(name = "NeedAnalysis")`: `suggestedCategory`, `suggestedProduct` as `LoanProductResponse`, `requiredDocuments`, `eligibility`, `estimatedOffer`, `reasons`).
- Create `loan/service/LoanNeedAnalysisService` + `LoanNeedAnalysisServiceImpl` (depends on `LoanProductRepository`; mock rules per Design Decisions; no `ProfileService` call; the product mapping helper from T5 is reused through a small package-visible mapper or `LoanProductService`). If a category has no product, fall back to PERSONAL and add a reason (defensive branch, test it).
- Create `loan/controller/LoanNeedController` (`POST /loan-needs/analyze`, 200, `operationId = "analyzeLoanNeed"`, `@Tag("Need Analysis")`, `@Valid @RequestBody`, responses 200, 400, 401).
- Tests:
  - `AnalyzeNeedRequestTest` (validator, mirror `ProfileDtoTest`): valid passes; null `profileId`, null/empty/blank `description` give "profileId is mandatory" / "description is mandatory"; negative or zero income/amount rejected; omitted optional fields pass; description at 2000 chars passes and 2001 fails.
  - `LoanNeedAnalysisServiceImplTest` (Mockito, table-driven): keyword mapping for each category incl. "home renovation" -> PERSONAL and a purchase phrase -> HOME and default -> PERSONAL; LIKELY with income 85000 and amount 800000 (reason text "Monthly income of 85000 exceeds product minimum of 25000."); NOT_ELIGIBLE with income below minimum (boundary: income equal to minimum is not NOT_ELIGIBLE, minimum minus 1 is); MAYBE when income or amount is missing; amount at exactly `minAmount` and `maxAmount` accepted, above max clamped with a reason; EMI equals the reducing-balance formula for a known case (assert numerically) and tenure is 36; reasons never empty; same input gives identical output (determinism).
  - `LoanNeedControllerTest` (`@WebMvcTest`): 200 with every contract field; only mandatory fields (no income or amount) gives 200; missing `profileId` gives 400 "profileId is mandatory"; missing/blank `description` gives 400; non-UUID `profileId` gives 400 (malformed body path); malformed JSON gives 400 "Malformed request body"; empty body gives 400; 401 without and with an invalid key.
- AC mapping: AC2 (200 fields, 400s), AC9.

---

**KAN6-T7: Create application** (FR-3, AC3, AC4)
- Create in `loan/dto`: `CreateLoanApplicationRequest`, `LoanApplicationResponse` (`@Schema(name = "LoanApplication")`: `applicationId`, `profileId`, `productId`, `requestedAmount`, `tenureMonths`, `purpose`, `status`, `loanAccountNumber` nullable, `requiredDocuments`, `createdAt`).
- Create `loan/service/LoanApplicationService` + `LoanApplicationServiceImpl` (constructor: `LoanApplicationRepository`, `LoanProductRepository`, `ProfileService`, later also `LoanDocumentRepository` and the account-number generator). `createApplication(CreateLoanApplicationRequest)` is `@Transactional`: `profileService.getProfile(profileId)` (propagates `ProfileNotFoundException`), then product lookup (`LoanProductNotFoundException`), then range check (`InvalidLoanRequestException`), then save with status DRAFT, priority NORMAL, `requiredDocuments` copied from the product.
- Create `loan/controller/LoanApplicationController` (`@RequestMapping("/loan-applications")`, `@Tag("Loan Applications")`) with `POST` returning 201, `operationId = "createLoanApplication"`, responses 201, 400, 401, 404.
- Tests:
  - `CreateLoanApplicationRequestTest` (validator): each mandatory field missing gives "<field> is mandatory"; `requestedAmount` 0 and negative rejected, smallest positive accepted; `tenureMonths` 0 and negative rejected, 1 accepted; `purpose` optional, 255 passes, 256 fails.
  - `LoanApplicationServiceImplTest` (Mockito): happy path (status DRAFT, null `loanAccountNumber`, documents copied from product, priority NORMAL, `createdAt` set); amount exactly min and exactly max accepted; min minus 0.01 and max plus 0.01 give 400; unknown profile gives `ProfileNotFoundException` and nothing is saved and the product repository is not touched; unknown product gives `LoanProductNotFoundException` and nothing saved; the returned DTO never exposes an entity.
  - `LoanApplicationControllerTest.create...` (`@WebMvcTest`, `@MockBean LoanApplicationService`, `@MockBean AuthService`): 201 full body; each of `profileId`, `productId`, `requestedAmount`, `tenureMonths` missing gives 400 with "<field> is mandatory"; amount 0 / negative and tenure 0 / negative give 400; non-UUID `profileId` gives 400; malformed JSON gives 400; service-thrown profile/product not found gives 404 `NOT_FOUND` ("Profile not found" / "Product not found"); out-of-range amount gives 400; 401 without and with an invalid key.
- AC mapping: AC3 (201 DRAFT, `requiredDocuments`), AC4 (400s, 404s), AC9.

---

**KAN6-T8: Document upload** (FR-4, AC5)
- Create `loan/dto/DocumentResponse` (`@Schema(name = "Document")`: `documentId`, `applicationId`, `documentType`, `fileName`, `validationStatus`, `uploadedAt`). Create `loan/service/DocumentValidator` (interface: `DocumentValidationResult validate(DocumentType type, String fileName, long sizeBytes)`; result carries `ValidationStatus` and `List<String> issues`), `MockDocumentValidator` (`@Component`, deterministic: for example a SALARY_SLIP whose file name contains "mismatch" gives NEEDS_REVIEW with an issue, everything else VALID; this is the extension point KAN-7 will call, the upload path does not apply the result), `LoanDocumentService` + `LoanDocumentServiceImpl` (`DocumentResponse upload(UUID applicationId, DocumentType type, MultipartFile file)` with filename sanitizing, empty-file check, application existence check, always `PENDING`, `issues` empty).
- Add `POST /loan-applications/{applicationId}/documents` to `LoanApplicationController` (`consumes = MULTIPART_FORM_DATA_VALUE`, 201, `operationId = "uploadDocument"`, `@RequestPart`/`@RequestParam` for `documentType` and `file`; `@Operation` with the multipart request body documented as required `documentType` + binary `file`; responses 201, 400, 401, 404).
- Modify `src/main/resources/application.yml`: `spring.servlet.multipart.max-file-size`, `max-request-size` (see Design Decisions).
- Tests:
  - `LoanDocumentServiceImplTest` (Mockito with `MockMultipartFile`): happy path returns PENDING with sanitized name (path-traversal names such as `..\\..\\evil.pdf` and `a/b/c.pdf` reduce to the base name; control characters stripped; blank name falls back to `document`); each `DocumentType` accepted; empty file gives 400; unknown application gives 404 and nothing saved; second upload of the same type is accepted (duplicates); upload accepted when application status is not DRAFT; 255-char name accepted and truncated beyond; file bytes and content are not logged (assert via captured output where practical).
  - `MockDocumentValidatorTest`: deterministic outputs for the documented cases.
  - `LoanApplicationControllerTest.upload...` (`@WebMvcTest`, `MockMultipartFile`): 201 with contract fields; missing `file` part gives 400; missing `documentType` gives 400; invalid `documentType` value gives 400; empty file gives 400; non-multipart/JSON body gives 415 or 400 with `{code,message}` and never 500; unknown application gives 404 "Application not found"; non-UUID `applicationId` gives 400; oversize upload gives 413/400 with `{code,message}`; 401 without and with an invalid key.
- AC mapping: AC5 (201 PENDING, 400 missing part or invalid type, 404), AC9.

---

**KAN6-T9: Submit application** (FR-5, AC6, AC7)
- Extend `LoanApplicationService` / `Impl`: `LoanApplicationResponse submit(UUID applicationId)` (`@Transactional`; order per Design Decisions; compares the application's `requiredDocuments` snapshot with the distinct document types present, ignoring `validationStatus`; reports missing types in enum order).
- Add `POST /loan-applications/{applicationId}/submit` to `LoanApplicationController` (200, `operationId = "submitLoanApplication"`, no body, responses 200, 401, 404, 409).
- Tests:
  - `LoanApplicationServiceImplTest` (extend): all required documents present -> SUBMITTED; one missing -> `DOCUMENTS_MISSING` listing exactly that type; none uploaded -> lists all four, comma-separated, in enum order; a required type present only with status INVALID or PENDING still counts as present; an extra OTHER document does not satisfy a required type; extra documents of other types do not mask a missing one; non-DRAFT (already SUBMITTED) -> `APPLICATION_NOT_DRAFT` and status unchanged; unknown id -> 404; a product with an empty required-document list submits straight away (boundary).
  - `LoanApplicationControllerTest.submit...`: 200 with `status = SUBMITTED`; 404, 409 `DOCUMENTS_MISSING` (body `message` "Missing documents - ADDRESS_PROOF"), 409 `APPLICATION_NOT_DRAFT`; non-UUID id gives 400; a request with a body is accepted/ignored; 401 without and with an invalid key.
- AC mapping: AC6, AC7, AC9.

---

**KAN6-T10: Disbursal transition and loan account number** (FR-6, AC8)
- Create `loan/service/LoanAccountNumberGenerator` (interface) + `RandomLoanAccountNumberGenerator` (`@Component`, `LN-<current year>-<6 random digits>` with `SecureRandom`, zero-padded; injectable `Clock` for the year).
- Extend `LoanApplicationService` / `Impl` with `LoanApplicationResponse advanceStatus(UUID applicationId)` and `LoanApplicationResponse reject(UUID applicationId)` (both `@Transactional`; legal steps per Design Decisions; on reaching DISBURSED: generate a number not present in `existsByLoanAccountNumber` (bounded retries, then fail with an internal error), set it, save, call `profileService.linkDisbursedLoan(profileId, applicationId, number)` inside the same transaction). Not exposed over HTTP; no controller change.
- Tests:
  - `LoanApplicationServiceImplTest` (extend): SUBMITTED -> UNDER_REVIEW -> APPROVED -> DISBURSED step by step; loan account number set only on DISBURSED; `linkDisbursedLoan` called once with the correct profile id, application id and the generated number; not called on earlier steps; DRAFT or DISBURSED or REJECTED advance gives `INVALID_STATUS_TRANSITION`; reject from UNDER_REVIEW works, reject from other states fails; unknown id gives 404; collision on the first generated number retries and uses the second; link failure (`ProfileNotFoundException` thrown by the mock) propagates.
  - `RandomLoanAccountNumberGeneratorTest`: matches `^LN-\d{4}-\d{6}$`; year equals the fixed clock's year; leading zeros preserved; repeated calls produce varying values.
  - Atomicity is proved in T12 against the real context (rollback when linking fails).
- AC mapping: AC8.

---

**KAN6-T11: OpenAPI contract-conformance tests** (NFR: generated spec matches the YAML)
- Extend `src/test/.../config/OpenApiDocumentationTest.java` (reuse its helpers):
  - paths and operationIds: `/loan-products` GET `listLoanProducts`, `/loan-needs/analyze` POST `analyzeLoanNeed`, `/loan-applications` POST `createLoanApplication`, `/loan-applications/{applicationId}/submit` POST `submitLoanApplication`, `/loan-applications/{applicationId}/documents` POST `uploadDocument`;
  - response codes exactly as in the YAML (list 200, 401; analyze 200, 400, 401; create 201, 400, 401, 404; submit 200, 401, 404, 409; upload 201, 400, 401, 404) and each operation requires `ApiKeyAuth`; `/status` and `/priority` paths must not appear;
  - parameters: `category` optional enum HOME, PERSONAL, BUSINESS, VEHICLE, EDUCATION; `applicationId` uuid path parameter; upload body is `multipart/form-data` with required `documentType` and binary `file`;
  - schemas `LoanProduct`, `AnalyzeNeedRequest`, `NeedAnalysis`, `CreateLoanApplicationRequest`, `LoanApplication`, `Document` expose exactly the contract fields, required lists, and enum values (status enum of six values, validationStatus four values, eligibility three values, DocumentType five values); `loanAccountNumber` is nullable.
- Open point: if exact schema names or required lists need `@Schema` annotations on the DTOs, add them in the DTO tasks rather than here; this task only asserts.
- AC mapping: contract/OpenAPI documentation requirement, AC9 (security on every operation).

---

**KAN6-T12: Integration test** (`@SpringBootTest`, AC1 to AC9)
- Create `loan/LoanApplicationApiIntegrationTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT)`, `TestRestTemplate`, key and `profileId` from `POST /auth/signup` as in `ProfileApiIntegrationTest`). Multipart calls use `MultiValueMap` with `ByteArrayResource` and a file name.
- Happy journey: list products (all five categories seeded, PL-001 values) and `?category=HOME` filter -> analyze ("home renovation", income 85000, amount 800000 gives PERSONAL, PL-001, LIKELY_ELIGIBLE, non-empty reasons) -> create application (201 DRAFT) -> submit before documents (409 `DOCUMENTS_MISSING` listing all four) -> upload three documents (201 PENDING) -> submit (409 listing `ADDRESS_PROOF`) -> upload the last document -> submit (200 SUBMITTED) -> submit again (409 `APPLICATION_NOT_DRAFT`).
- Disbursal: call the real `LoanApplicationService.advanceStatus` three times, assert DISBURSED and `loanAccountNumber` matching `LN-\d{4}-\d{6}`, then `GET /profiles/{id}/linked-products` shows `productType=LOAN`, `applicationId` equal to the application id, `productNumber` equal to the account number; `?productType=LOAN` includes it.
- Atomicity: use `@SpyBean`/`@MockBean ProfileService` in a second small context (or a dedicated nested test class) where `linkDisbursedLoan` throws; assert the application status stays APPROVED and `loanAccountNumber` stays null after the failed `advanceStatus`. Mirror `SignUpRollbackIntegrationTest`.
- Negatives: no key and invalid key give 401 on all five endpoints; unknown profile (create) 404; unknown product 404; unknown application 404 (submit, upload); non-UUID id 400; invalid category 400; missing description 400; malformed JSON 400; out-of-range amount 400; upload with missing part and with invalid type 400; oversize upload (a file above the configured limit) returns `{code,message}` and not 500 if practical to generate in test, otherwise covered in T8.
- Optional: assert captured logs (`OutputCaptureExtension`) contain neither file content nor the description text.
- AC mapping: AC1 to AC9 end to end.

---

**KAN6-T13: Quality gate**
- Run `mvn -B verify` from `backend/`; record command, result and measured JaCoCo line and branch coverage (both >= 80%). Fix real gaps with tests; do not weaken assertions or lower the threshold.
- Confirm still green and unchanged: `ProfileApiIntegrationTest`, `ProfileControllerTest`, `ProfileServiceImplTest`, `AuthApiIntegrationTest`, `SignUpRollbackIntegrationTest`, `GlobalExceptionHandlerTest` original cases, `OpenApiDocumentationTest` original cases, the KAN-4/KAN-5 enforcement rows.
- Produce an AC traceability table (AC1 to AC9 + contract docs + coverage) mapping each AC to named tests for the PR "Test Evidence" section.
- Convention checks: constructor injection only; no entity in any controller or service return type; only `ProfileService` and `ProfileNotFoundException` imported from `com.bankpilot.profile`; a single `@RestControllerAdvice`; no file content, PII or description text in logs; no stack traces in any response; no `/status` or `/priority` code added.
- Branch, commit and PR actions are outside this plan (delivery workflow).

## 2. Dependency Notes

| Task | Needs | Why |
|------|-------|-----|
| T4 | T3 | Entities use `DocumentType`, `ApplicationStatus`, `ValidationStatus`, `ApplicationPriority`, created in T3. |
| T5 | T2, T3 | Reads `LoanProductRepository`/`LoanProduct` and the enums from T3; T2 removes the `/loan-products` stub so the app context has no ambiguous mapping. |
| T6 | T2, T3 | Needs seeded product lookup via `LoanProductRepository` and the DTO mapper from T5 (same package, take the mapper with T5 or duplicate-free reuse; coordinate so T5 lands first if the mapper lives in T5). T2 removes the analyze stub. |
| T7 | T1, T2, T3, T4 | Throws `LoanProductNotFoundException`/`InvalidLoanRequestException` (T1); stub removal (T2); product repository (T3); application entity and repository (T4). |
| T8 | T1, T2, T4, T7 | Throws `ApplicationNotFoundException` (T1); stub removal (T2); `LoanDocument` entity (T4); adds a method to `LoanApplicationController` created in T7 (same file, sequencing avoids conflicts). |
| T9 | T1, T2, T4, T7, T8 | `DocumentsMissingException`, `ApplicationNotDraftException` (T1); stub removal (T2); needs documents repository (T4); extends `LoanApplicationService`/controller from T7; T8 so the integration path has documents to check (and to serialise edits to the shared controller). |
| T10 | T1, T4, T7, T9 | `InvalidStatusTransitionException` (T1); `loanAccountNumber` column and repository query (T4); extends `LoanApplicationService` from T7; transitions start from SUBMITTED produced by T9. |
| T11 | T5 to T9 | Needs the annotated controllers to generate the spec. |
| T12 | T5 to T10 | End-to-end journey, uses the real beans for all features including `advanceStatus`. |
| T13 | T11, T12 | Coverage and AC evidence are meaningful only when all code and tests exist. |

Parallelism: T1, T2, T3 are independent. After T3, T4, T5 and T6 can proceed in parallel (T5 and T6 do not touch application entities). T11 and T12 can run in parallel after T10 (T11 only needs T9).

## 3. Blocked Tasks

Ready now (no blockers): KAN6-T1, KAN6-T2, KAN6-T3.

| Task | Blocked on | Unblocked when |
|------|-----------|----------------|
| KAN6-T4 | T3 | Enums and `LoanProduct` exist. |
| KAN6-T5 | T2, T3 | The five loan stubs are removed and `LoanProductRepository` plus seeder exist. |
| KAN6-T6 | T2, T3 (and T5 if the product mapper is shared) | Stub removed, products available, mapper available. |
| KAN6-T7 | T1, T2, T3, T4 | Exceptions/handler, stub removal, product and application persistence exist. |
| KAN6-T8 | T1, T2, T4, T7 | `LoanApplicationController`/service from T7 are merged into the branch. |
| KAN6-T9 | T1, T2, T4, T7, T8 | Upload merged (shared controller and service files). |
| KAN6-T10 | T1, T4, T7, T9 | Submit merged so SUBMITTED applications exist for the transition chain. |
| KAN6-T11 | T5, T6, T7, T8, T9 | All five endpoints are annotated and the context starts. |
| KAN6-T12 | T5 to T10 | All features, including `advanceStatus`, are in place. |
| KAN6-T13 | T11, T12 | All tests are written and passing locally. |

No external blockers: Jira and Confluence are not outstanding dependencies, and `ProfileService.linkDisbursedLoan` (KAN-5) is already merged.

## Open Points and Assumptions

- Mock AI rules, the 409 code `APPLICATION_NOT_DRAFT`, `INVALID_STATUS_TRANSITION`, and the check ordering (profile 404 before product 404, not-DRAFT before documents-missing) are assumptions from the brief; flag them in the PR "Known Limitations". Interest rate selection (lower bound for LIKELY, midpoint for MAYBE, upper bound for NOT) means the response will not reproduce the YAML example value 11.5 exactly; the example is illustrative.
- File bytes are not persisted (metadata only). Revisit if KAN-7 needs content-based validation.
- Disbursal has no endpoint, so it is only reachable via the service (tests and a future KAN-7 or scheduler). A scheduler is deliberately not planned.
- The `loan` package depends on `profile.service.ProfileService` and `profile.exception.ProfileNotFoundException` by explicit decision, which differs from the "no cross-capability dependency" convention; keep it to those two types.
- `OpenApiConfig` info title still reads "BankPilot - Auth API" (excluded from JaCoCo, not part of operations); leave unless the reviewer wants a neutral title.
- Jira AC ids beyond AC1 to AC9 in the brief were not available; T13's traceability table must be checked against the Jira issue text.

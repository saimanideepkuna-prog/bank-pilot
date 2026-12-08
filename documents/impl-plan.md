# Implementation Plan: KAN-7 Backend: Notifications and Status API (docs/api/03-notification-status-api.yaml)

Branch: `feature/KAN-7-notifications-status-api` (from `feature/backend-impl`, which is at 89d026a and contains KAN-4, KAN-5, KAN-6). Module: `backend/bankpilot-app` (base package `com.bankpilot`, new package `com.bankpilot.notification`). Build and test from `backend/` with `mvn -B verify`.

Sources: requirements brief KAN-7 (acceptance criteria plus analyst defaults), `docs/api/03-notification-status-api.yaml` (source of truth), `docs/api/02-loan-application-api.yaml`, `.claude/rules/*`.

Priority of this plan: a WORKING SOLUTION EXECUTABLE VIA THE APIs, fast. Core implementation tasks come first, then a small set of tests (one `@SpringBootTest` journey plus a few focused unit and controller tests). No boundary matrices, no OpenAPI conformance test. The build must compile and every existing test must still pass.

## Repository State (verified by reading the code)

- Scaffolding exists (`backend/pom.xml`, `backend/bankpilot-app/pom.xml`). No scaffolding task. JaCoCo gate (line and branch >= 80%, `com/bankpilot/config/**` excluded) is bound to `verify`.
- `ApiKeyAuthFilter` is deny-by-default. All four new paths are protected with no auth change.
- Profile (KAN-5): `ProfileService.getProfile(UUID)` throws `ProfileNotFoundException` ("Profile not found"); `linkDisbursedLoan(profileId, applicationId, loanAccountNumber)` exists. `GlobalExceptionHandler` already maps `ProfileNotFoundException` to 404 NOT_FOUND and `TypeMismatchException` to 400 "<param> is invalid" (non-UUID id, bad `type`/`unreadOnly` value); an unreadable body gives 400 "Malformed request body" (covers an invalid priority enum value). `@Valid` failures give 400 with the first sorted message.
- Loan (KAN-6) code that changes the design (see "Findings That Change The Design" below): `LoanApplication` entity, `ApplicationStatus`, `ValidationStatus`, `ApplicationPriority` (enum in `loan.entity`), `LoanDocument`, `DocumentValidator` + `MockDocumentValidator`, `ApplicationNotFoundException` (404 NOT_FOUND "Application not found", already mapped through `LoanException`), and `LoanApplicationService.advanceStatus(UUID)` / `reject(UUID)` (service-level, no HTTP).
- Tests: `ContractStubController` (test-only) still stubs the four contract 03 paths, plus 04 paths. `ContractEndpointsEnforcementTest` has `realProfileEndpoints()`, `realLoanEndpoints()`, `realEndpoints()` and `stubbedEndpoints()`. There is no `src/test/resources` folder today.

## Findings That Change The Design

1. `LoanApplication` already has `ApplicationPriority priority` (NORMAL default; its Javadoc says KAN-7 changes it). Use that column as the single source of the priority value. The new notification entity stores only the extras (reason, deadline, updatedAt). Name it `PriorityDetail`, not `ApplicationPriority` (the loan enum already has that simple name).
2. `ApplicationNotFoundException` already exists in `com.bankpilot.loan.exception` and is mapped to 404 NOT_FOUND "Application not found" by `handleLoanException`. Reuse it; do NOT create a second class and do not add a handler for it.
3. A document validator already exists: `loan.service.DocumentValidator` (`validate(type, fileName, sizeBytes)` returning `DocumentValidationResult(status, issues)`) and `MockDocumentValidator` (SALARY_SLIP whose file name contains "mismatch" gives NEEDS_REVIEW, everything else VALID). Reuse it; do not create a new validator in the notification package.
4. KAN-6 upload always stores `validationStatus = PENDING` and deliberately ignores the validator result. Existing tests assert this (`LoanDocumentServiceImplTest`, `LoanApplicationApiIntegrationTest`, `LoanUploadSizeLimitIntegrationTest`, `LoanApplicationControllerTest`). So validation is computed on read in the status service, by calling `DocumentValidator.validate` for each stored `LoanDocument`. The persisted value and the upload response stay PENDING. No loan persistence change for validation.
5. `MockDocumentValidatorTest` (existing) expects the "mismatch" file-name rule. Keep that rule (DECISION, deviates from the analyst default "SALARY_SLIP always NEEDS_REVIEW"; the demo gets both VALID and NEEDS_REVIEW salary slips by choosing the file name). Only change the issue text to the contract wording "Income on payslip (85000) does not match bank statement credits (62000)." (the existing test only asserts `contains("does not match")` and size 1) and add `sizeBytes == 0 -> INVALID`. NOTE: the upload API rejects empty files with 400 before validation, so INVALID is not reachable through HTTP; it is a unit-tested branch only, and "Re-upload <TYPE>" for INVALID is likewise unit-tested only.
6. `LoanApplication` has no `updatedAt`. The status API needs one and the progression job needs the time of the last transition. Add a nullable `Instant updatedAt` to `LoanApplication` (nullable because `LoanDisbursalIntegrationTest` and other tests save applications without it; fall back to `createdAt` when null). Set it in `submit`, `advanceStatus`, `reject`.
7. Disbursal is already fully implemented: `advanceStatus` generates `LN-<year>-<6 digits>` (via `LoanAccountNumberGenerator`), saves, and calls `ProfileService.linkDisbursedLoan` in the same transaction (rolled back together on failure). The scheduler only has to call `advanceStatus`; do not re-implement number generation or linking.
8. `submit` throws `DocumentsMissingException` (409) while documents are missing, which rolls the transaction back. So a DOCUMENT_REQUEST created at submit time would never persist. Create DOCUMENT_REQUEST on upload only (decision). Submit only produces the SUBMITTED STATUS_UPDATE.
9. Upload currently checks `applicationRepository.existsById`; the hook needs only the application id, so that stays as is.
10. Existing `@SpringBootTest` contexts will run the new `@Scheduled` job. With the default 5 s delay it could advance applications that existing integration tests expect to stay put (for example `LoanApplicationApiIntegrationTest` submits and then calls `advanceStatus` itself). Mitigation is part of T7: add `src/test/resources/application.properties` (loaded alongside `application.yml`, which a test `application.yml` would shadow) with a very large `step-delay-seconds` and `poll-interval-ms`.
11. `LoanApplicationServiceImplTest` and `LoanDocumentServiceImplTest` use `@InjectMocks` with constructor injection. Adding an `ApplicationEventPublisher` constructor argument makes it null in those tests (NPE on publish). Both tests need one added `@Mock ApplicationEventPublisher` (no assertion changes).
12. Springdoc: the DTO named `ApplicationStatus` in the contract would collide with the enum `com.bankpilot.loan.entity.ApplicationStatus` if enums are emitted as components. Name the record `ApplicationStatusResponse` and use `@Schema(name = "ApplicationStatusResponse")`; JSON field names still match the contract. Use `@Schema(name = "Notification")`, `"PriorityResult"`, `"SetPriorityRequest"`, `"DocumentValidation"` for the others.
13. Convention tension (accepted): the rules say no compile-time dependency between capabilities. The notification package depends on `loan` (repositories, entities, `LoanApplicationService`, `DocumentValidator`, events) and `profile` (`ProfileService`). Direction is one way: notification -> loan -> profile. The loan package depends on nothing in notification; it only publishes Spring events that are defined in the loan package. No circular bean or package dependency.

## Design Decisions Applied

- Layout: `com.bankpilot.notification.{controller, service, repository, entity, dto, exception}`, plus `com.bankpilot.loan.event` for the two event records.
- Integration style: Spring application events, synchronous `@EventListener` (runs in the publisher's transaction, so a rolled-back disbursal also rolls back its notification). Events: `ApplicationStatusChangedEvent(UUID applicationId, UUID profileId, ApplicationStatus newStatus)` and `DocumentUploadedEvent(UUID applicationId)`.
- Entities: `Notification` (UUID id via `GenerationType.UUID`, `profileId`, `NotificationType type`, `title`, `message`, nullable `applicationId`, `read` stored in column `is_read`, `Instant createdAt` truncated to micros, `long seq`, internal nullable `referenceKey` for de-dup, never exposed). `seq` comes from a small `NotificationSequence` component (AtomicLong seeded from max(seq) on first use; single instance demo). `PriorityDetail` (id = applicationId, `reason`, `deadline` LocalDate, `updatedAt`).
- Ordering: repository returns the profile's notifications, service sorts/filters in Java (`unreadOnly`, `type` combine); order is `createdAt` desc then `seq` desc.
- Priority update rules: validate body (`@Valid`, `priority` mandatory) -> deadline before today gives 400 "deadline must be a future date" (today accepted) -> load application (404). URGENT: set `LoanApplication.priority`, upsert `PriorityDetail`, bump `LoanApplication.updatedAt`, create one URGENT_ALERT only when the previous priority was not URGENT (repeat URGENT is idempotent, only reason/deadline update), return a fixed non-empty suggestion list ("Pre-approved top-up of 100000 on your existing loan", "Overdraft facility up to 50000"). NORMAL: set priority NORMAL, delete `PriorityDetail`, no alert, empty suggestions, deadline null.
- Status read: `status`, `priority` from the application; `documents` from `LoanDocumentRepository.findByApplicationIdOrderByUploadedAtAsc` with validation computed through `DocumentValidator`; `pendingItems` = "Upload <TYPE>" for each required document type with no uploaded document (in required order) then "Re-upload <TYPE>" for INVALID documents; `nextStep` per the brief text table; `updatedAt` = max(application `updatedAt` or `createdAt`, latest document `uploadedAt`).
- Progression job: `StatusProgressionJob` in `notification.service`, `@Scheduled(fixedDelayString and initialDelayString = ${bankpilot.status-progression.poll-interval-ms:1000})`; public `advanceDueApplications()` loads applications in SUBMITTED, UNDER_REVIEW, APPROVED (new repository method `findByStatusIn`), picks those whose `updatedAt` (or `createdAt`) plus `bankpilot.status-progression.step-delay-seconds` (default 5) is not after now, and calls `LoanApplicationService.advanceStatus(id)` for each, one step per call, each in its own transaction, catching and logging per-application failures (id only, no PII). Idempotent: DISBURSED and REJECTED are never selected; the `@Version` column guards concurrent runs. `@EnableScheduling` goes on a new `config/SchedulingConfig`.
- Errors: new `NotificationException` base (status, code, message; same shape as `LoanException`) with `NotificationNotFoundException` ("Notification not found", 404 NOT_FOUND) and `InvalidPriorityRequestException` (400 BAD_REQUEST). One new handler in the existing `GlobalExceptionHandler`.
- Controllers follow the `ProfileController` / `LoanApplicationController` style: `@Tag`, `@Operation(operationId from the contract)`, `@ApiResponse` 200/400/401/404, `security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)`. Controller classes: `ApplicationStatusController` (`/loan-applications/{applicationId}/status` and `/priority`, class mapping `/loan-applications`, distinct from `LoanApplicationController` paths) and `NotificationController` (`/profiles/{profileId}/notifications`, `/notifications/{notificationId}/read`, mapped at method level). No PII in logs.

## 1. Task Table

| ID | Title | Priority | Depends On | Status |
|----|-------|----------|------------|--------|
| T1 | Loan-side hooks: events, `updatedAt`, `findByStatusIn`, publish from submit/advance/reject/upload | P0 | none | Ready |
| T2 | Notification persistence and error foundation: entity, sequence, repository, exceptions, handler | P0 | none | Ready |
| T3 | Notification service and API: list (filters, newest first) and mark read, with controller | P0 | T2 | Blocked (waiting on T2) |
| T4 | Event listener creating STATUS_UPDATE and de-duplicated DOCUMENT_REQUEST notifications | P0 | T1, T2 | Blocked (waiting on T1, T2) |
| T5 | Application status API: status service, validator tweak, DTOs, GET status endpoint | P0 | T1 | Blocked (waiting on T1) |
| T6 | Priority API: `PriorityDetail`, priority service, PUT priority endpoint, URGENT_ALERT | P0 | T2, T5 | Blocked (waiting on T2, T5) |
| T7 | Auto status progression job, scheduling config, property, test properties | P0 | T1, T4 | Blocked (waiting on T1, T4) |
| T8 | One end-to-end `@SpringBootTest` journey | P1 | T3, T4, T5, T6, T7 | Blocked (waiting on T3, T4, T5, T6, T7) |
| T9 | Focused unit and controller tests | P2 | T3, T4, T5, T6, T7 | Blocked (waiting on T3, T4, T5, T6, T7) |
| T10 | Final `mvn -B verify` and coverage gap fix | P1 | T8, T9 | Blocked (waiting on T8, T9) |

Suggested order: T1 and T2 in parallel, then T3, T4, T5 (parallel), then T6, T7, then T8, T9, T10.

### T1 - Loan-side hooks (P0, Ready)
- Create: `loan/event/ApplicationStatusChangedEvent.java`, `loan/event/DocumentUploadedEvent.java` (records).
- Modify: `loan/entity/LoanApplication.java` (nullable `Instant updatedAt` + getter/setter); `loan/repository/LoanApplicationRepository.java` (`List<LoanApplication> findByStatusIn(Collection<ApplicationStatus>)`); `loan/service/LoanApplicationServiceImpl.java` (inject `ApplicationEventPublisher`; in `submit`, `advanceStatus`, `reject` set `updatedAt` and publish `ApplicationStatusChangedEvent` after save; on DISBURSED publish after the profile link call, so a link failure rolls back everything); set `updatedAt` also in `createApplication`; `loan/service/LoanDocumentServiceImpl.java` (inject publisher, publish `DocumentUploadedEvent` after save).
- Modify existing tests (mock wiring only): `LoanApplicationServiceImplTest` and `LoanDocumentServiceImplTest` add `@Mock ApplicationEventPublisher`.
- AC: groundwork for status updates, document requests, and status API `updatedAt`.
- Tests: existing loan suite must pass unchanged apart from the added `@Mock`.
- Blocked: no.

### T2 - Notification persistence and error foundation (P0, Ready)
- Create: `notification/entity/Notification.java`, `notification/entity/NotificationType.java` (EMI_REMINDER, KYC_RENEWAL, DOCUMENT_REQUEST, STATUS_UPDATE, URGENT_ALERT), `notification/service/NotificationSequence.java`, `notification/repository/NotificationRepository.java` (`findByProfileId`, `existsByApplicationIdAndTypeAndReferenceKeyAndReadFalse`, `findMaxSeq`), `notification/exception/NotificationException.java`, `NotificationNotFoundException.java`, `InvalidPriorityRequestException.java`.
- Modify: `exception/GlobalExceptionHandler.java` (add `@ExceptionHandler(NotificationException.class)` returning `ApiError(code, message)` with the exception status).
- AC: 404 "Notification not found"; 400 "deadline must be a future date"; groundwork for notification types and newest-first ordering.
- Tests: none separate (covered by T8/T9).
- Blocked: no.

### T3 - Notification service and API (P0, waits on T2)
- Create: `notification/dto/NotificationResponse.java` (`@Schema(name = "Notification")`; fields per contract, `read` serialized as `read`), `notification/service/NotificationService.java` + `NotificationServiceImpl.java` (`list(profileId, unreadOnly, type)` checks `ProfileService.getProfile` then filters and sorts; `markRead(notificationId)` idempotent; internal `create(profileId, type, title, message, applicationId, referenceKey)` used by T4 and T6), `notification/controller/NotificationController.java` (`GET /profiles/{profileId}/notifications?unreadOnly=false&type=`, `PUT /notifications/{notificationId}/read`).
- Modify (test infra, same task to keep the build green): remove the `listNotifications` and `markRead` mappings from `src/test/.../auth/security/ContractStubController.java` (and unused imports); in `ContractEndpointsEnforcementTest` add `realNotificationEndpoints()` for those two paths to `realEndpoints()` and drop them from `stubbedEndpoints()`.
- AC: endpoints 3 and 4 (filters combine, newest first, 404 for unknown profile and notification, 400 for non-UUID id or invalid `type`/`unreadOnly`).
- Tests: in T9.
- Blocked: until T2 is done.

### T4 - Event listener (P0, waits on T1, T2; needs `NotificationService.create` from T3 or call the repository directly)
- Create: `notification/service/NotificationEventListener.java` with `@EventListener` for `ApplicationStatusChangedEvent` (STATUS_UPDATE for the event's profile, title "Application status updated", message "Your application status is now <STATUS>.", applicationId set) and `DocumentUploadedEvent` (load application; for each required document type with no uploaded document, create DOCUMENT_REQUEST "Please upload your <type> to continue your loan application." unless an unread one with `referenceKey = "DOC:<TYPE>"` already exists for that application).
- Prefer the repository plus `NotificationSequence` directly (small private factory method) so T4 does not wait on T3 code; if done after T3, call `NotificationService.create`.
- AC: STATUS_UPDATE on every status change incl. SUBMITTED; DOCUMENT_REQUEST de-duplicated while unread; EMI_REMINDER and KYC_RENEWAL are enum/filter only.
- Tests: in T8/T9.
- Blocked: until T1 and T2.

### T5 - Application status API (P0, waits on T1)
- Create: `notification/dto/ApplicationStatusResponse.java` (`@Schema(name = "ApplicationStatusResponse")`; fields applicationId, status, priority, documents, pendingItems, nextStep, updatedAt), `notification/dto/DocumentValidationResponse.java` (`@Schema(name = "DocumentValidation")`), `notification/service/ApplicationStatusService.java` + `ApplicationStatusServiceImpl.java` (read-only; uses `LoanApplicationRepository`, `LoanDocumentRepository`, `DocumentValidator`; throws the existing `ApplicationNotFoundException`), `notification/controller/ApplicationStatusController.java` (`@RequestMapping("/loan-applications")`, `GET /{applicationId}/status`).
- Modify: `loan/service/MockDocumentValidator.java` (contract issue text; `sizeBytes == 0` gives INVALID; keep the "mismatch" file-name rule); `MockDocumentValidatorTest` (add one INVALID test; existing assertions still hold). Test infra: remove the `getStatus` stub mapping and move the status path into the real endpoints list of `ContractEndpointsEnforcementTest`.
- AC: endpoint 1, document validation results, pendingItems and nextStep table, 404 "Application not found".
- Tests: in T8/T9.
- Blocked: until T1 (`updatedAt`).

### T6 - Priority API (P0, waits on T2, T5)
- Create: `notification/entity/PriorityDetail.java`, `notification/repository/PriorityDetailRepository.java`, `notification/dto/SetPriorityRequest.java` (`@NotNull(message = "priority is mandatory") ApplicationPriority priority`, `reason`, `LocalDate deadline`; `@Schema(name = "SetPriorityRequest")`), `notification/dto/PriorityResultResponse.java` (`@Schema(name = "PriorityResult")`), `notification/service/ApplicationPriorityService.java` + `ApplicationPriorityServiceImpl.java` (rules in "Design Decisions Applied"; check deadline before lookup; URGENT_ALERT through `NotificationService.create` only on NORMAL to URGENT transition).
- Modify: `ApplicationStatusController.java` (add `PUT /{applicationId}/priority` with `@Valid @RequestBody`); test infra: remove the `updatePriority` stub mapping (and `PutMapping` import if unused) and move the priority path into the real endpoints list; update the Javadoc of `ContractStubController` so it says only contract 04 is stubbed.
- AC: endpoint 2 (URGENT suggestions, NORMAL reset, 400 for missing/invalid priority or past deadline, 404 for unknown application, idempotent repeat, no duplicate alert).
- Tests: in T8/T9.
- Blocked: until T2 (alert creation) and T5 (controller class).

### T7 - Auto status progression (P0, waits on T1, T4)
- Create: `notification/service/StatusProgressionJob.java` (`@Component`, constructor-injected `LoanApplicationRepository`, `LoanApplicationService`, `@Value("${bankpilot.status-progression.step-delay-seconds:5}") long`, plus `Clock` or `Instant.now()`), `config/SchedulingConfig.java` (`@Configuration @EnableScheduling`), `src/test/resources/application.properties` with `bankpilot.status-progression.step-delay-seconds=86400` and `bankpilot.status-progression.poll-interval-ms=3600000` so existing integration tests are not disturbed.
- Modify: `src/main/resources/application.yml` (document `bankpilot.status-progression.step-delay-seconds: 5` and `poll-interval-ms: 1000`).
- AC: demo progression SUBMITTED to UNDER_REVIEW to APPROVED to DISBURSED, a STATUS_UPDATE per step (through T1 events and T4 listener), loanAccountNumber set and loan linked at DISBURSED (already done by `advanceStatus`), idempotent and transactional.
- Tests: in T8/T9.
- Blocked: until T1 and T4.

### T8 - End-to-end `@SpringBootTest` journey (P1, waits on T3 to T7)
- Create: `src/test/java/com/bankpilot/notification/NotificationApiIntegrationTest.java` (`RANDOM_PORT`, `TestRestTemplate`, key and `profileId` from `POST /auth/signup` as in `LoanApplicationApiIntegrationTest`). Use `properties = {"bankpilot.status-progression.step-delay-seconds=0"}` and call `StatusProgressionJob.advanceDueApplications()` directly (the large poll interval from the test `application.properties` keeps the scheduler quiet).
- Journey: create PL-001 application (amount 100000) -> status DRAFT with 4 "Upload ..." pending items and the DRAFT nextStep -> upload SALARY_SLIP named with "mismatch" -> status shows NEEDS_REVIEW with the issue, other 3 pending -> notifications contain DOCUMENT_REQUEST for the 3 missing types, a second upload does not duplicate the remaining ones -> upload remaining documents, submit -> STATUS_UPDATE (SUBMITTED) -> PUT priority URGENT gives suggestions and one URGENT_ALERT, repeating URGENT gives no second alert, past deadline gives 400 "deadline must be a future date", NORMAL resets (empty suggestions) -> unknown application gives 404 on status and priority -> run job three times -> DISBURSED, `GET /profiles/{id}/linked-products` shows the LOAN with the application id -> notifications: 4 STATUS_UPDATE newest first, `unreadOnly=true` and `type=` filters, mark one read (idempotent), unknown notification 404, unknown profile 404, `type=BAD` 400, no key 401.
- AC: all four endpoints and the main behaviours through the real context.
- Blocked: until T3 to T7.

### T9 - Focused unit and controller tests (P2, waits on T3 to T7)
Keep to a few classes, happy path plus the key error each:
- `notification/controller/NotificationControllerTest` and `notification/controller/ApplicationStatusControllerTest` (`@WebMvcTest` plus `@MockBean AuthService`, copy `ProfileControllerTest`): 200 body shape, 404 mapped from service exception, 400 missing `priority`, 400 non-UUID id, 400 malformed body.
- `notification/service/ApplicationStatusServiceImplTest` (Mockito): pending items and nextStep for DRAFT with and without pending items and for each later status, "Re-upload" for an INVALID document, 404.
- `notification/service/ApplicationPriorityServiceImplTest` (Mockito): URGENT creates one alert, repeat URGENT no second alert, NORMAL resets, past deadline 400 before lookup, today accepted.
- `notification/service/NotificationServiceImplTest` and `NotificationEventListenerTest` (Mockito): sort/filter combination, mark-read idempotence, DOCUMENT_REQUEST de-dup, STATUS_UPDATE creation.
- `notification/service/StatusProgressionJobTest` (Mockito): due application advanced, not-due skipped, one failure does not stop the others.
- Blocked: until T3 to T7.

### T10 - Final verification (P1, waits on T8, T9)
- Run `mvn -B verify` from `backend/`. All existing tests must pass. If the JaCoCo gate (line and branch >= 80%) fails because the lean test set lowers the ratio, add only targeted tests for the lowest-coverage new classes; do not weaken the gate or existing tests. Start the app with `mvn -pl bankpilot-app spring-boot:run` and smoke the four endpoints with an API key from `/auth/signup` (Swagger UI at `/api/v1/swagger-ui.html`).

## 2. Dependency Notes

- T1 first on the loan side: events, `updatedAt` and `findByStatusIn` are consumed by T4 (listener reacts to events), T5 (status `updatedAt`) and T7 (due-time check).
- T2 is the base for every notification-producing task (T3 service, T4 listener, T6 alert) and defines the exceptions the handler and T6 need.
- T3 owns `NotificationService.create`. T4 and T6 can reuse it (or T4 can use the repository directly to avoid waiting).
- T4 needs T1 (events exist and are published) and T2 (entity and repository).
- T5 needs T1 only for `updatedAt`; it does not depend on notifications.
- T6 extends the controller class created in T5 (same file, so sequence it after T5) and needs T2/T3 to create the alert.
- T7 needs T1 (`findByStatusIn`, `updatedAt`, events published by `advanceStatus`) and T4 (so every step produces its STATUS_UPDATE). The test properties file is part of T7 so that adding `@Scheduled` cannot disturb existing tests.
- Stub removal in `ContractStubController` is done inside T3, T5 and T6 (one path group each), because a real controller and a stub with the same mapping cause an "Ambiguous mapping" failure at startup in `ContractEndpointsEnforcementTest`.
- T8 and T9 need the finished production code; T10 closes the loop.

## 3. Blocked Tasks

| Task | Cannot start until | Unblocked by |
|------|--------------------|--------------|
| T3 | T2 | `Notification` entity, repository, `NotificationNotFoundException`, handler |
| T4 | T1, T2 | Loan events published, notification entity and repository present |
| T5 | T1 | `LoanApplication.updatedAt` available |
| T6 | T2, T5 | Alert creation foundation; `ApplicationStatusController` exists |
| T7 | T1, T4 | `findByStatusIn` and `updatedAt`; listener produces STATUS_UPDATE |
| T8 | T3, T4, T5, T6, T7 | All endpoints and the job implemented |
| T9 | T3, T4, T5, T6, T7 | Production classes exist |
| T10 | T8, T9 | All tests written |

Ready now: T1, T2 (independent, can run in parallel).

## Assumptions and Open Points

- The salary-slip mismatch is triggered by a file name containing "mismatch" (KAN-6 rule kept to avoid changing existing tests). Switching to "every SALARY_SLIP is NEEDS_REVIEW" is a one-line change but requires editing `MockDocumentValidatorTest`; confirm only if the demo needs it.
- DOCUMENT_REQUEST is raised on upload only (see Finding 8). Optionally also on application creation (one more event in T1) if the demo should show requests before the first upload; not in this plan.
- `PUT /priority` also bumps `LoanApplication.updatedAt` and writes `LoanApplication.priority`, so it saves the application (optimistic `@Version`); a rare clash with the scheduler returns 409 CONFLICT through the existing handler.
- Out of scope: EMI_REMINDER / KYC_RENEWAL generation, officer booking (contract 04), OpenAPI conformance tests, REJECTED transitions through the job (job never rejects).

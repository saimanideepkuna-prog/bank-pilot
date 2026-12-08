# Implementation Plan: KAN-5 Backend: Customer Profile API (docs/api/01-customer-profile-api.yaml)

Branch: `feature/KAN-5-customer-profile-api` (from `feature/backend-impl`). Module: `backend/bankpilot-app` (base package `com.bankpilot`). Build and test from `backend/` with `mvn -B verify` (JaCoCo line and branch >= 80%, `com/bankpilot/config/**` excluded).

Sources: requirements brief (FR-1 to FR-6, NFRs, user decisions), [docs/api/01-customer-profile-api.yaml](../docs/api/01-customer-profile-api.yaml) (source of truth), `.claude/rules/spring-boot-conventions.md`, `.claude/rules/testing-standards.md`, `.claude/rules/delivery-workflow.md`.

## Repository State (verified)

- Scaffolding exists (`backend/pom.xml`, `backend/bankpilot-app`, springdoc 2.8.x, JaCoCo gate). No scaffolding task is needed.
- Existing in `com.bankpilot.profile`: `entity/{Profile, ProfileType, Tier}`, `repository/ProfileRepository` (`JpaRepository<Profile, UUID>`), `service/{ProfileService, ProfileServiceImpl}` with only `UUID createCustomerProfile(name, email, phone)`. `AuthServiceImpl` calls it on CUSTOMER signup. Extend, never replace or change its signature or behaviour.
- Missing: `profile/controller`, `profile/dto`, `profile/exception`, `LinkedProduct` entity plus enums plus repository, and the new service methods.
- `ApiKeyAuthFilter` is deny-by-default and already protects `/profiles/**`. It reads the key through `AuthService.resolveApiKey` and returns 401 through the `HandlerExceptionResolver`. No filter change is needed (FR-6 is satisfied by wiring and tests only).
- `GlobalExceptionHandler` (`com.bankpilot.exception`, extends `ResponseEntityExceptionHandler`) handles `AuthException`, validation (400, first sorted message), unreadable body (400 "Malformed request body") and generic 500. It has no NOT_FOUND handler. `MethodArgumentTypeMismatchException` currently falls through to the inherited handler (generic "Bad Request" message); it needs an explicit override.
- `src/test/java/com/bankpilot/auth/security/ContractStubController` stubs all 17 contract paths. Four of those mappings duplicate the real profile endpoints and would cause an ambiguous-mapping failure in every `@SpringBootTest` that imports the stub. `ContractEndpointsEnforcementTest` also asserts "valid key -> 2xx" for every stub row. That cannot hold for the real endpoints (for example `POST /profiles` with no body gives 400), so the test must be split.
- `@WebMvcTest(ProfileController.class)` loads the `ApiKeyAuthFilter` bean. Controller tests therefore need `@MockBean AuthService` (stub `resolveApiKey` to return a `UserResponse` for a valid key and to throw `UnauthorizedException` for missing/invalid). Follow `AuthControllerTest`.
- `OpenApiConfig` (excluded from JaCoCo) already defines `API_KEY_SCHEME = "ApiKeyAuth"` and a global security requirement. Profile endpoints inherit the global requirement. Add no per-operation `@SecurityRequirements` there, so the generated spec matches the contract's global `security`.

## Design Decisions Applied

- Layout: `com.bankpilot.profile.{controller, service (interface + Impl), repository, entity, dto, exception}`. The profile package has no compile-time dependency on any loan package.
- UUID ids via `GenerationType.UUID` for `Profile` (existing) and `LinkedProduct` (new). The contract mandates UUID, which overrides the `IDENTITY` default in the rules.
- Service methods map entity to DTO (per conventions) and return DTOs; entities are never returned from controller or service. `createCustomerProfile` keeps returning `UUID`.
- New enums go in `profile.entity` next to `ProfileType`: `LinkedProductType {ACCOUNT, LOAN, CARD}` and `LinkedProductStatus {ACTIVE, CLOSED}`.
- Errors: new `ProfileNotFoundException` in `profile.exception` ("Profile not found"), mapped by the single `GlobalExceptionHandler` to 404 `{code: NOT_FOUND}`. No try/catch in controllers or services. No stack traces. Never log email or phone.
- Validation (Jakarta, declarative on DTOs, messages "<field> is mandatory" / "<field> must ..."): `@NotNull` on enums, `@NotBlank` plus `@Size(max=255)` on `name`, `phone`, `productNumber`, `@NotBlank @Email @Size(max=255)` on `email`. No phone or productNumber format check.
- `linkProduct` order: body validation (400) runs before the profile lookup (404). Manual link defaults: `status=ACTIVE`, `balance=0`, `currency=INR`, `applicationId=null`. Duplicates are allowed (no uniqueness constraint, no 409).
- `linkDisbursedLoan(UUID profileId, UUID applicationId, String loanAccountNumber)`: a service-level hook only, with no new endpoint. It creates a `LOAN` `LinkedProduct` with `applicationId` set, `productNumber = loanAccountNumber`, and the same ACTIVE/0/INR defaults. An unknown profile raises `ProfileNotFoundException`. KAN-6 (contract 02) will call it later.
- List ordering: add a `createdAt` column on `LinkedProduct` for deterministic ordering. It is internal and not exposed in the DTO. Confirm with the developer if a different ordering is preferred; the contract does not specify one.
- Persistence: H2 in-memory, `ddl-auto` as already configured, no migrations.

## 1. Task Table

Ordered by dependency (earliest-doable first). Every task includes its own tests. All tasks are `Not Started`.

| ID | Title | Priority | Depends On | Status | Readiness |
|----|-------|----------|------------|--------|-----------|
| KAN5-T1 | Not-found exception and `GlobalExceptionHandler` additions (404, type-mismatch 400) | High | none | Not Started | Ready |
| KAN5-T2 | `LinkedProduct` persistence (enums, entity, repository) | High | none | Not Started | Ready |
| KAN5-T7 | Retire the 4 profile stub mappings and rework enforcement test | High | none | Not Started | Ready |
| KAN5-T3 | Profile DTOs with Bean Validation | High | T2 | Not Started | Blocked (waiting on T2) |
| KAN5-T4 | `ProfileService`: createProfile, getProfile, linkProduct, listLinkedProducts | High | T1, T2, T3 | Not Started | Blocked (waiting on T1, T2, T3) |
| KAN5-T5 | `ProfileService.linkDisbursedLoan` hook (AC7, service-level only) | High | T1, T2, T4 | Not Started | Blocked (waiting on T1, T2, T4) |
| KAN5-T6 | `ProfileController`: 4 endpoints with OpenAPI annotations | High | T1, T3, T4, T7 | Not Started | Blocked (waiting on T1, T3, T4, T7) |
| KAN5-T8 | OpenAPI contract-conformance test for the 4 operations | Medium | T6 | Not Started | Blocked (waiting on T6) |
| KAN5-T9 | `@SpringBootTest` integration test: full profile journey (incl. loan hook) | High | T5, T6, T7 | Not Started | Blocked (waiting on T5, T6, T7) |
| KAN5-T10 | Quality gate: `mvn -B verify`, coverage >= 80%, AC evidence | High | T8, T9 | Not Started | Blocked (waiting on T8, T9) |

Recommended execution order: T1, T2, T7 (parallel) then T3, T4, T5, T6, T8, T9, T10. T3 only needs the enums from T2, so T3 can start as soon as T2 lands.

### 1.1 Task Details

Traceability note: the brief and Jira numbering use acceptance criteria AC1a to AC8c. The Requirement Analyst brief confirms only that AC7 is the disbursed-loan link. The AC column below maps each task to the functional requirement (FR) it covers. Before T10, the developer must map each Jira AC id (AC1a to AC8c) to a named test, using the FR mapping as the guide. The AC ids were not independently verified here.

---

**KAN5-T1: Not-found exception and handler additions** (FR-2, FR-3, FR-4 errors; NFR single handler)
- Create: `profile/exception/ProfileNotFoundException.java` (RuntimeException, message "Profile not found").
- Modify: `exception/GlobalExceptionHandler.java`:
  - `@ExceptionHandler(ProfileNotFoundException.class)` returns 404 `ApiError("NOT_FOUND", "Profile not found")`.
  - Override `handleTypeMismatch` to return 400 `ApiError("BAD_REQUEST", ...)`. It must cover a non-UUID path variable and an invalid `productType` query value, with a short message such as "<parameter> is invalid". Do not echo stack traces or internal class names.
- Tests: extend `src/test/java/com/bankpilot/exception/GlobalExceptionHandlerTest.java` using its throwaway `ThrowingController`:
  - not-found maps to 404 `NOT_FOUND` / "Profile not found";
  - type mismatch on a UUID path variable gives 400 `BAD_REQUEST`;
  - type mismatch on an enum request parameter gives 400 `BAD_REQUEST`;
  - the 500 body is still generic.
- AC mapping: FR-2 (404, non-UUID 400), FR-3/FR-4 (404, invalid enum query 400), NFR error shape.

---

**KAN5-T2: `LinkedProduct` persistence** (FR-3, FR-4, FR-5 storage)
- Create in `profile/entity`: `LinkedProductType` (ACCOUNT, LOAN, CARD), `LinkedProductStatus` (ACTIVE, CLOSED), `LinkedProduct` (table `linked_products`):
  - `@Id @GeneratedValue(strategy = GenerationType.UUID) UUID linkId`;
  - `UUID profileId` (non-null);
  - `@Enumerated(STRING) productType` (non-null);
  - `productNumber` (non-null);
  - nullable `UUID applicationId`;
  - `@Enumerated(STRING) status` (non-null);
  - `double balance`;
  - `currency` (non-null);
  - `Instant createdAt` (internal ordering).
  - No unique constraint on (`profileId`, `productNumber`) because duplicates are allowed.
- Create `profile/repository/LinkedProductRepository` (`JpaRepository<LinkedProduct, UUID>`) with `findByProfileIdOrderByCreatedAtAsc(UUID)` and `findByProfileIdAndProductTypeOrderByCreatedAtAsc(UUID, LinkedProductType)`.
- Tests: `profile/repository/LinkedProductRepositoryTest` (`@DataJpaTest`):
  - save and read back with the generated UUID;
  - a null `applicationId` persists;
  - the list is scoped to the profile and ordered;
  - the `productType` filter works;
  - saving two links with the same `productNumber` for one profile succeeds (duplicates allowed);
  - an empty result for a profile with no links.
- Existing `ProfileRepositoryTest` must stay green.
- AC mapping: FR-3 (defaults persisted, duplicates), FR-4 (filter, empty list), FR-5 (`applicationId` stored).

---

**KAN5-T3: Profile DTOs with Bean Validation** (FR-1, FR-3 validation; NFR validation and entity isolation)
- Create in `profile/dto`: `CreateProfileRequest` (`profileType`, `name`, `email`, `phone`), `ProfileResponse` (`profileId`, `profileType`, `name`, `email`, `phone`, `tier`, `createdAt`), `LinkProductRequest` (`productType`, `productNumber`), `LinkedProductResponse` (`linkId`, `profileId`, `productType`, `productNumber`, `applicationId`, `status`, `balance`, `currency`). Records or classes are both fine, matching the existing `auth.dto` style. Add `@Schema` where the generated spec needs the contract names (schema names `Profile`, `LinkedProduct`, `CreateProfileRequest`, `LinkProductRequest`).
- Validation rules as in "Design Decisions Applied". Messages: "profileType is mandatory", "name is mandatory", "email is mandatory", "email is invalid", "phone is mandatory", "productType is mandatory", "productNumber is mandatory", and "<field> must be at most 255 characters" for oversize values.
- Tests: `profile/dto/ProfileDtoTest` using a plain `Validator` (mirror `AuthDtoTest`):
  - valid object passes;
  - each mandatory field missing, null or blank fails with the expected message;
  - an email without `@` fails;
  - boundary: 255 characters passes, 256 fails for `name`, `email`, `phone`, `productNumber`;
  - an odd phone format and productNumber format are accepted (no format check).
- AC mapping: FR-1 and FR-3 (missing field, invalid email, boundary).

---

**KAN5-T4: `ProfileService` extension (create, get, link, list)** (FR-1 to FR-4)
- Modify `profile/service/ProfileService.java` and `ProfileServiceImpl.java` (add `LinkedProductRepository` through the constructor; keep `createCustomerProfile` unchanged):
  - `ProfileResponse createProfile(CreateProfileRequest)`: tier `STANDARD`, `createdAt = Instant.now()`.
  - `ProfileResponse getProfile(UUID)`: throws `ProfileNotFoundException` when missing.
  - `LinkedProductResponse linkProduct(UUID profileId, LinkProductRequest)`: throws `ProfileNotFoundException` when the profile is missing; defaults ACTIVE / 0 / INR / `applicationId` null.
  - `List<LinkedProductResponse> listLinkedProducts(UUID profileId, LinkedProductType productType)`: throws `ProfileNotFoundException` when the profile is missing; a null type means no filter; an empty list when none.
- Private entity-to-DTO mapping helpers. No PII logging.
- Tests: extend `profile/service/ProfileServiceImplTest` (Mockito):
  - createProfile applies tier STANDARD and a non-null `createdAt`, and maps every field;
  - getProfile found and not found;
  - linkProduct defaults and unknown profile (and verify nothing is saved on 404);
  - duplicate `productNumber` links both succeed (no exception);
  - list with and without filter, empty list, unknown profile;
  - the existing `createCustomerProfile` tests unchanged and green.
- AC mapping: FR-1 (tier STANDARD), FR-2, FR-3 (defaults, duplicates, 404), FR-4 (filter, empty, 404).

---

**KAN5-T5: `linkDisbursedLoan` hook** (FR-5 / AC7)
- Modify `ProfileService` / `ProfileServiceImpl`: add `LinkedProductResponse linkDisbursedLoan(UUID profileId, UUID applicationId, String loanAccountNumber)` creating a `LOAN` link with `applicationId` set and `productNumber = loanAccountNumber`, status ACTIVE, balance 0, currency INR. Unknown profile raises `ProfileNotFoundException`. No new endpoint, no dependency on a loan package (verify imports).
- Tests: extend `ProfileServiceImplTest`:
  - the saved entity has `productType = LOAN`, `applicationId` equal to the argument, `productNumber` equal to `loanAccountNumber`, and the default status/balance/currency;
  - unknown profile raises `ProfileNotFoundException` and saves nothing;
  - the returned DTO carries the `applicationId`.
- The visible-in-list behaviour is asserted in T9.
- AC mapping: FR-5 / AC7.

---

**KAN5-T6: `ProfileController`** (FR-1 to FR-4, FR-6)
- Create `profile/controller/ProfileController.java`: `@RestController`, `@RequestMapping("/profiles")`, `@Tag(name = "Profiles")` / `"Linked Products"`, constructor injection of the `ProfileService` interface only, no logic.
  - `POST /profiles`: 201, `@Valid @RequestBody CreateProfileRequest`, `operationId = "createProfile"`.
  - `GET /profiles/{profileId}`: 200, `@PathVariable UUID`, `operationId = "getProfile"`.
  - `GET /profiles/{profileId}/linked-products`: 200 returning the array, `@RequestParam(required = false) LinkedProductType productType`, `operationId = "listLinkedProducts"`.
  - `POST /profiles/{profileId}/linked-products`: 201, `@Valid @RequestBody LinkProductRequest`, `operationId = "linkProduct"`.
  - `@Operation` plus `@ApiResponse` on every endpoint, copying the `AuthController` style: success with the DTO schema, 400 / 401 / 404 with `ApiError` where the contract lists them (POST /profiles: 201, 400, 401; GET /profiles/{id}: 200, 401, 404; list: 200, 401, 404; link: 201, 400, 401, 404). Reference `OpenApiConfig.API_KEY_SCHEME` in the `security` attribute, as `AuthController.getCurrentUser` does.
- Tests: `profile/controller/ProfileControllerTest` (`@WebMvcTest(ProfileController.class)`, `@MockBean ProfileService`, `@MockBean AuthService`):
  - POST /profiles: happy path 201 with full body and `tier=STANDARD`; each mandatory field missing gives 400 `BAD_REQUEST`; invalid email gives 400; invalid `profileType` enum gives 400; boundary 255 chars gives 201 and 256 gives 400 on text fields; malformed JSON gives 400 "Malformed request body"; missing and invalid key give 401 `UNAUTHORIZED` "Missing or invalid API key" (service never called).
  - GET /profiles/{id}: 200; unknown id gives 404 `NOT_FOUND` "Profile not found"; non-UUID gives 400; 401 without key.
  - POST linked-products: 201 with the `LinkedProduct` body; missing `productType` / `productNumber` gives 400; invalid `productType` gives 400; 256-char `productNumber` gives 400; malformed JSON gives 400; unknown profile gives 404; invalid body AND unknown profile gives 400 (validation first, and the service is not invoked); 401.
  - GET linked-products: array; empty array; `?productType=LOAN` passes the filter to the service; invalid `?productType=FOO` gives 400; unknown profile gives 404; non-UUID gives 400; 401.
- AC mapping: FR-1 to FR-4, FR-6.

---

**KAN5-T7: Retire the profile stub mappings and rework enforcement** (FR-6; keeps the KAN-4 enforcement coverage)
- Modify `src/test/java/com/bankpilot/auth/security/ContractStubController.java`: remove the 4 profile mappings (`POST /profiles`, `GET /profiles/{profileId}`, `GET|POST /profiles/{profileId}/linked-products`). Keep every stub for contracts 02, 03 and 04 (including `GET /profiles/{profileId}/notifications`, which belongs to contract 03). Update the class comment.
- Modify `ContractEndpointsEnforcementTest`: split `contractEndpoints()` into `stubbedEndpoints()` (contracts 02 to 04) and `realProfileEndpoints()` (the 4 profile rows).
  - Stubbed rows: unchanged assertions (401 no key, 401 invalid key, 2xx customer key, 2xx employee key, 401 after a replaced key).
  - Real profile rows: 401 with no key; 401 with an invalid key; 401 with a replaced key (and the new key is not 401); with a valid customer key and with a valid employee key assert `status != 401` (not 2xx, because bodies are absent or the profile id is unknown, which gives 400/404). Real 2xx behaviour is covered in T6 and T9.
- Sequencing: this task has no dependencies. It must land before or together with T6 so `mvn verify` is never red from an ambiguous mapping.
- AC mapping: FR-6 (all 4 endpoints reject missing, invalid and rotated keys; customer and employee have equal access).

---

**KAN5-T8: OpenAPI contract-conformance test** (NFR: generated OpenAPI matches the contract)
- Modify `src/test/java/com/bankpilot/config/OpenApiDocumentationTest.java` (`@SpringBootTest`, fetch `/v3/api-docs`) and add assertions:
  - the paths `/profiles` (POST), `/profiles/{profileId}` (GET), `/profiles/{profileId}/linked-products` (GET and POST) exist with operationIds `createProfile`, `getProfile`, `listLinkedProducts`, `linkProduct`;
  - each operation requires `ApiKeyAuth` (global or per-operation) and documents exactly the response codes listed in the YAML (POST /profiles: 201, 400, 401; GET profile: 200, 401, 404; list: 200, 401, 404; link: 201, 400, 401, 404);
  - the `productType` query parameter is optional with enum ACCOUNT/LOAN/CARD; `profileId` is a `uuid` path parameter;
  - schemas `Profile`, `LinkedProduct`, `CreateProfileRequest`, `LinkProductRequest` expose the contract fields (`LinkedProduct.applicationId` nullable, `balance` number/double) and `profileType` / `tier` / `status` enum values.
- Open point: `OpenApiConfig` info title is "BankPilot - Auth API". It is excluded from JaCoCo and not part of the contract's operations. Leave it unless the reviewer wants a neutral title; do not let this block the task.
- AC mapping: DoD "generated OpenAPI matches the contract".

---

**KAN5-T9: Integration test** (all FRs; testing standards: one `@SpringBootTest` per feature)
- Create `profile/ProfileApiIntegrationTest` (`@SpringBootTest` + `@AutoConfigureMockMvc`, real H2 and real filter, key obtained from `POST /auth/signup`), in the style of `AuthApiIntegrationTest`:
  - create (201) -> get (200, same fields) -> link two products, one with a duplicate `productNumber` (201 each, defaults ACTIVE/0/INR, `applicationId` null) -> list returns all -> `?productType=` filter returns only matches -> a profile with no links returns `[]`;
  - call `ProfileService.linkDisbursedLoan(profileId, applicationId, "LN-2024-000456")` on the real bean, then `GET .../linked-products` shows an entry with `productType=LOAN`, `applicationId` set, `productNumber` equal to the loan account number, and `?productType=LOAN` includes it;
  - negative: no key and invalid key give 401 on all 4 endpoints; unknown profile gives 404 (get, list, link); non-UUID id gives 400; invalid enum value for the body and for the query gives 400; missing field and malformed JSON give 400;
  - regression: customer signup still auto-creates a profile that is retrievable through `GET /profiles/{profileId}` using the `profileId` returned by signup.
  - Confirm captured logs contain neither email nor phone (optional, via `OutputCaptureExtension`).
- AC mapping: end-to-end FR-1 to FR-6, AC7 visible in list.

---

**KAN5-T10: Quality gate** (Definition of Done)
- Run `mvn -B verify` from `backend/`. Capture measured JaCoCo line and branch coverage and confirm both >= 80%. Fix real gaps with tests; never lower the threshold or weaken assertions.
- Confirm these existing tests still pass unchanged: `SignUpRollbackIntegrationTest`, `ProfileServiceImplTest` (original cases), `ProfileRepositoryTest`, `AuthServiceImplTest`, `AuthApiIntegrationTest`.
- Produce an AC traceability table mapping every Jira AC (AC1a to AC8c) to a test method name (the PR "Test Evidence" section).
- Check conventions: constructor injection only, no entity returned from a controller or service, no `com.bankpilot.loan` import in `profile`, no PII in logs.
- Record: command, result, coverage figures, changed files, residual risks. Branch, commit and PR actions are outside this plan (handled by the delivery workflow).

## 2. Dependency Notes

| Task | Needs | Why |
|------|-------|-----|
| T3 | T2 | DTOs reference `LinkedProductType` and `LinkedProductStatus`, which T2 creates in `profile.entity`. |
| T4 | T1 | The service throws `ProfileNotFoundException`, created in T1. |
| T4 | T2 | The service reads and writes `LinkedProduct` through `LinkedProductRepository`. |
| T4 | T3 | Service method signatures take and return the DTOs. |
| T5 | T1, T2 | The hook throws `ProfileNotFoundException` and writes a `LinkedProduct` with `applicationId`. |
| T5 | T4 | Same files (`ProfileService`, `ProfileServiceImpl`, `ProfileServiceImplTest`) and shares the link-creation and mapping code; sequencing avoids merge conflicts. |
| T6 | T1 | 404 and 400 responses (not-found, type mismatch) come from handler additions. |
| T6 | T3, T4 | The controller binds the DTOs and delegates to the service interface. |
| T6 | T7 | Without removing the 4 stub mappings, the application context fails with ambiguous mappings in any test that imports the stub; the build would go red. |
| T7 | none | The rework is valid before and after the controller exists: no/invalid/replaced key gives 401 from the filter regardless of routing, and the valid-key assertion is "not 401". |
| T8 | T6 | Needs the annotated controller to generate the spec. |
| T9 | T5, T6, T7 | Exercises the controller, the loan hook and the enforcement end to end; the stubs must be gone from the context. |
| T10 | T8, T9 | Coverage and AC evidence are meaningful only when all code and tests exist (T8 and T9 transitively cover T1 to T7). |

Parallelism: T1, T2 and T7 are independent. After T2, T3 can run while T1 is finished. T8 and T9 can proceed in parallel once T6 (and T5 for T9) are done.

## 3. Blocked Tasks

Ready now (no blockers): KAN5-T1, KAN5-T2, KAN5-T7.

| Task | Blocked on | Unblocked when |
|------|-----------|----------------|
| KAN5-T3 | T2 | `LinkedProductType` / `LinkedProductStatus` enums exist. |
| KAN5-T4 | T1, T2, T3 | `ProfileNotFoundException`, `LinkedProductRepository` and the DTOs exist. |
| KAN5-T5 | T1, T2, T4 | The service extension from T4 is merged into the branch (same files). |
| KAN5-T6 | T1, T3, T4, T7 | Handler additions, DTOs, service methods exist, and the 4 stub mappings are removed. |
| KAN5-T8 | T6 | `ProfileController` is annotated and the app context starts. |
| KAN5-T9 | T5, T6, T7 | The controller, the loan hook, and the rewritten enforcement test are in place. |
| KAN5-T10 | T8, T9 | All tests are written and passing locally. |

No external blockers: no Jira or Confluence dependency is outstanding, and the loan application feature (KAN-6) is intentionally out of scope.

## Open Points

- Jira AC ids (AC1a to AC8c) were not available to this planning step beyond the brief; the T10 traceability table must be built against the Jira issue text.
- `LinkedProduct.createdAt` is an internal ordering column not described in the contract. It is a design choice for deterministic list ordering; drop it if the reviewer prefers an unordered list.
- `OpenApiConfig` title still reads "BankPilot - Auth API" (see T8).
- The brief says a non-UUID id gives 400; this relies on the new type-mismatch handler in T1, not on controller code.

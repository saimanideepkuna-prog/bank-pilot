# Implementation Plan: KAN-4 Backend: Auth API (05-auth-api.yaml)

Sources: Jira KAN-4 requirements brief (FR1-FR4, FR6, NFR), [docs/api/05-auth-api.yaml](../docs/api/05-auth-api.yaml), [docs/flow.md](../docs/flow.md), `.claude/rules/spring-boot-conventions.md`, `.claude/rules/testing-standards.md`, `implementation-quality` skill.

## Repository State and Layout Decision

- `backend/` is empty: no `pom.xml`, no module, no code. Scaffolding is therefore the first task.
- **Single Spring Boot application, layout reconciled with the multi-module rule:** `backend/pom.xml` is a parent/aggregator (Spring Boot parent, Java 17, dependency management, JaCoCo plugin management) with exactly one module, `backend/bankpilot-app/`. This keeps the `backend/<module>/src/...` paths the conventions and testing standards expect and leaves room for more modules. All `mvn` commands run from `backend/`.
- **Package layout** (base `com.bankpilot`, one sub-package set per capability as the conventions require):
  - `com.bankpilot.auth.{controller,service,repository,entity,dto,exception,security}`
  - `com.bankpilot.profile.{service,repository,entity}`: minimal slice only, no controller (contract 01 is out of scope).
  - `com.bankpilot.exception.GlobalExceptionHandler`: the single app-wide `@RestControllerAdvice` (one per application).
  - `com.bankpilot.config`: `OpenApiConfig`, `PasswordEncoder` bean. Excluded from JaCoCo, so no logic goes here.
- **Cross-capability rule:** `auth` depends only on the `ProfileService` interface, never on profile entities or repositories.
- **Runtime:** context path `/api/v1`, port 8080, H2 in-memory, Spring Data JPA.
- **ID strategy deviation:** the conventions default to `GenerationType.IDENTITY`. The contract requires UUID `userId`/`profileId` (Jira requirement), so entities use UUID ids.
- **Lint:** not essential per the user decision and skipped. `mvn verify` (compile + tests + JaCoCo check) is the build gate.
- **Filter error shaping:** the `x-api-key` filter runs before MVC. It hands its 401 to the `HandlerExceptionResolver` so `GlobalExceptionHandler` remains the only place that builds `{code, message}` bodies.

## 1. Task Table

All tasks are `Done`.

| ID | Title | Module | Priority | Depends On | Status | Readiness |
|----|-------|--------|----------|------------|--------|-----------|
| KAN4-T1 | Scaffold parent POM, `bankpilot-app` module, app config and JaCoCo gate | `backend/`, `backend/bankpilot-app` | High | none | Done | Complete |
| KAN4-T2 | Add 401 UNAUTHORIZED responses to `docs/api/01-04` contracts | `docs/api` | Medium | none | Done | Complete |
| KAN4-T3 | Error model, auth exceptions and `GlobalExceptionHandler` | `bankpilot-app` | High | T1 | Done | Complete |
| KAN4-T4 | `User` entity and repository | `bankpilot-app` | High | T1 | Done | Complete |
| KAN4-T5 | Minimal `profile` slice (entity, repository, `ProfileService`) | `bankpilot-app` | High | T1 | Done | Complete |
| KAN4-T6 | API key generator/hasher and BCrypt password encoder | `bankpilot-app` | High | T1 | Done | Complete |
| KAN4-T7 | Auth DTOs and `AuthService` (signup, login, resolve key) | `bankpilot-app` | High | T3, T4, T5, T6 | Done | Complete |
| KAN4-T8 | `AuthController`: `POST /auth/signup`, `POST /auth/login` | `bankpilot-app` | High | T7 | Done | Complete |
| KAN4-T9 | `ApiKeyAuthFilter`: path-based x-api-key enforcement | `bankpilot-app` | High | T3, T7 | Done | Complete |
| KAN4-T10 | `GET /auth/me` endpoint | `bankpilot-app` | High | T8, T9 | Done | Complete |
| KAN4-T11 | Enforcement coverage for every contract 01-04 path (test stub) | `bankpilot-app` | High | T8, T9 | Done | Complete |
| KAN4-T12 | OpenAPI/Swagger configuration and spec accuracy | `bankpilot-app` | Medium | T8, T10 | Done | Complete |
| KAN4-T13 | `@SpringBootTest` integration test: full auth journey | `bankpilot-app` | High | T10, T11, T12 | Done | Complete |
| KAN4-T14 | Quality gate: `mvn verify`, coverage >= 80% line and branch, evidence | `backend/` | High | T13 (and T2 for docs) | Done | Complete |

Recommended execution order: T1, T2 (parallel), then T3-T6 (parallel), T7, T8, T9, T10, T11, T12, T13, T14.

### 1.1 Task Descriptions

Every task that adds production code includes its tests, per the testing standards (positive, negative, boundary, malformed-JSON where an endpoint is involved).

**KAN4-T1: Scaffold** (NFR: build passes, coverage)
- `backend/pom.xml`: Spring Boot 3.x parent, Java 17, `<modules>` with `bankpilot-app`.
- `backend/bankpilot-app/pom.xml`: starters for web, validation, data-jpa; H2 (runtime); `springdoc-openapi-starter-webmvc-ui` (2.x line); `spring-security-crypto` only (BCrypt, avoids Spring Security auto-configuration); test starter.
- `BankPilotApplication` in `com.bankpilot`.
- `application.yml`: `server.port=8080`, `server.servlet.context-path=/api/v1`, H2 in-memory, `ddl-auto` for the demo, no logging of request bodies.
- JaCoCo: `prepare-agent`, `report`, and a `check` goal bound to `verify` with BUNDLE rules for LINE >= 0.80 and BRANCH >= 0.80; exclude `com/bankpilot/config/**`.
- Acceptance: `mvn verify` runs from `backend/` with a context-load smoke test. The threshold stays at 0.80 (never lowered).

**KAN4-T2: Contract documentation edit** (Requirement: add 401 to docs/api 01-04)
- In each of `01`-`04`, add `components/responses/Unauthorized` (Error schema, example `code: UNAUTHORIZED`, `message: Missing or invalid API key`) and a `'401'` response referencing it on every operation:
  - 01: 4 operations (`/profiles` POST, `/profiles/{profileId}` GET, `/profiles/{profileId}/linked-products` GET and POST).
  - 02: 5 operations.
  - 03: 4 operations.
  - 04: 4 operations.
- Documentation only; no other contract changes; `05-auth-api.yaml` unchanged.
- Acceptance: all 17 operations list 401; YAML stays valid and `$ref`s resolve.

**KAN4-T3: Error model and handler** (NFR: error body `{code, message}`, no stack traces; FR1-FR3 error codes)
- `ErrorResponse` DTO `{code, message}`.
- Auth exceptions in `com.bankpilot.auth.exception`: `UsernameTakenException` (409 `USERNAME_TAKEN`, "Username already exists"), `InvalidCredentialsException` (401 `INVALID_CREDENTIALS`, "Invalid username or password"), `UnauthorizedException` (401 `UNAUTHORIZED`, "Missing or invalid API key").
- `GlobalExceptionHandler`: bean-validation failures (`MethodArgumentNotValidException`) and malformed JSON (`HttpMessageNotReadableException`) map to 400 `BAD_REQUEST` with the first field message; a catch-all returns a generic 500 body after `log.error(...)` with no internal detail.
- Tests: `@WebMvcTest` with a throwaway test controller for each mapping, including that the 500 body contains no exception text.

**KAN4-T4: User persistence** (FR1, FR2, FR3, FR6)
- `User` entity (table name `users`, as `user` is reserved): UUID id, `userType`, `name`, `email`, `phone`, `username` (unique, case-sensitive), `passwordHash`, nullable `employeeId`, nullable `profileId`, nullable unique `apiKeyHash` (one active key per user).
- `UserRepository`: `findByUsername`, `findByApiKeyHash`, `existsByUsername`.
- `@DataJpaTest`: save and find; the unique-username constraint rejects `alice` vs `alice` and allows `alice` vs `Alice`; the key hash lookup works; the old hash is not found after replacement.

**KAN4-T5: Minimal profile slice** (FR1: customer signup auto-creates profile; compatible with contract 01)
- `Profile` entity matching contract 01 `Profile`: UUID `profileId`, `profileType` (`INDIVIDUAL`, `JOINT`, `SMALL_BUSINESS`), `name`, `email`, `phone`, `tier` (`STANDARD`, `PREMIUM`), `createdAt`.
- `ProfileRepository`; `ProfileService` interface with `createCustomerProfile(name, email, phone)` returning the profile id, and `ProfileServiceImpl` (`INDIVIDUAL`, `STANDARD`, `createdAt = now`).
- No `/profiles` controller (contract 01 not in scope).
- Tests: `@DataJpaTest` for the repository; Mockito unit test for the service (defaults applied).

**KAN4-T6: Key and password primitives** (Assumptions: `bp_` + 32 hex from `SecureRandom`, SHA-256 hash stored; BCrypt)
- `ApiKeyGenerator` produces `bp_` + 32 lowercase hex chars (128 bits) from a `SecureRandom`.
- `ApiKeyHasher` produces a SHA-256 hex digest.
- `PasswordEncoder` bean (`BCryptPasswordEncoder`) in `config`.
- Tests: key format regex, uniqueness over N generations, hash is deterministic and differs from the plain key, hash never equals the input.

**KAN4-T7: Auth service** (FR1, FR2, FR3, FR6)
- DTOs in `auth.dto`:
  - `SignUpRequest`: `userType` and `name` `@NotNull`/`@NotBlank`, `@Email email`, `@NotBlank phone`, `@Size(min=4) username`, `@Size(min=8) password`, `@Size(max=255)` on text fields.
  - `employeeId` required when `BANK_EMPLOYEE`: declarative, via a class-level constraint or `@AssertTrue`, message "employeeId is required for BANK_EMPLOYEE".
  - `LoginRequest`, `AuthResponse`, `UserResponse`.
  - Messages follow "`<field> is mandatory`" / "`<field> must ...`".
- `AuthService` interface and `AuthServiceImpl` (`@Transactional`, constructor injection):
  - **signup:** duplicate username raises `UsernameTakenException`, including the `DataIntegrityViolationException` race on the unique constraint. It BCrypt-hashes the password, creates the profile through `ProfileService` for `CUSTOMER` only, ignores `employeeId` for `CUSTOMER`, issues a key and stores only its hash, and returns the plain key once. Profile and user are saved in the same transaction (a failure rolls back both).
  - **login:** unknown user and wrong password both raise `InvalidCredentialsException` with the same message, and a dummy BCrypt check runs for an unknown user. A success replaces `apiKeyHash` and returns the new key.
  - **resolve key:** hash the presented key, look it up, otherwise raise `UnauthorizedException`.
  - Never log passwords or keys.
- Tests (Mockito): customer and employee signup, `profileId` null for employee, `employeeId` ignored for customer, duplicate username, race on constraint, rollback when the profile step fails, login success rotates the key, wrong password, unknown user, resolve valid/invalid/null/blank key, response never contains a password or hash.

**KAN4-T8: Signup and login endpoints** (FR1, FR2; NFR contract fidelity, conventions)
- `AuthController`, thin, depends on `AuthService` only. `POST /auth/signup` returns 201; `POST /auth/login` returns 200. `@Operation` and `@ApiResponse` for 201/200, 400, 409 (signup) and 401 (login).
- `@WebMvcTest` positive/negative set per endpoint: happy path; each missing mandatory field; boundary `username` length 3 (400) / 4 (201), `password` length 7 (400) / 8 (201); invalid email; unknown `userType`; employee without `employeeId` (400); malformed JSON (400); duplicate username (409 `USERNAME_TAKEN`); wrong credentials (401 `INVALID_CREDENTIALS`); response excludes password.

**KAN4-T9: API key filter** (FR4, FR6; Assumption: 401 precedence; public paths)
- `ApiKeyAuthFilter` (`OncePerRequestFilter`, `@Component`, in `auth.security`, not `config`, so it is counted for coverage).
- **Path-based, deny-by-default:** it protects every path under the context path except an explicit allow-list: `POST /auth/signup`, `POST /auth/login`, Swagger UI (`/swagger-ui.html`, `/swagger-ui/**`) and `/v3/api-docs/**`. Contract 01-04 paths are therefore protected without any reference to controllers that do not exist yet.
- Uses `servletPath` (context path stripped). Matching is exact and case-sensitive; trailing-slash and `..` variants must not bypass it.
- A missing/blank/invalid/revoked key goes to the `HandlerExceptionResolver` as `UnauthorizedException`, so the 401 happens before body parsing, validation and routing (unknown or malformed requests return 401, not 400/404). A valid key proceeds, with the authenticated user id stored as a request attribute for `/auth/me`.
- Tests: `@WebMvcTest`/unit with mocked `AuthService`: public paths pass without a key; protected paths with no key, blank key, wrong key give 401 `UNAUTHORIZED`; a valid key passes; a public path does not accept `GET /auth/signup` bypass (the method is part of the rule); 401 body shape; the key is never logged.

**KAN4-T10: `GET /auth/me`** (FR3)
- Endpoint added to `AuthController` with `@Operation`, `@ApiResponse` 200/401. It reads the authenticated user from the request attribute set by the filter and returns `UserResponse` (`employeeId` and `profileId` nullable).
- Tests: `@WebMvcTest` happy path for customer (with `profileId`) and employee (with `employeeId`, `profileId` null); 401 without key and with an invalid key.

**KAN4-T11: Enforcement across contracts 01-04** (FR4, FR6)
- Test-only `@RestController` stub under `src/test/java` (never in `src/main`) that exposes every contract path and method, with the real path patterns:
  - 01: `POST /profiles`, `GET /profiles/{profileId}`, `GET|POST /profiles/{profileId}/linked-products`.
  - 02: `GET /loan-products`, `POST /loan-needs/analyze`, `POST /loan-applications`, `POST /loan-applications/{applicationId}/submit`, `POST /loan-applications/{applicationId}/documents`.
  - 03: `GET /loan-applications/{applicationId}/status`, `PUT /loan-applications/{applicationId}/priority`, `GET /profiles/{profileId}/notifications`, `PUT /notifications/{notificationId}/read`.
  - 04: `GET /branches`, `GET /officers`, `POST /bookings`, `POST /feedback`.
- Parameterized `@SpringBootTest` + MockMvc over every row: no key = 401, invalid key = 401, revoked key (after re-login) = 401, valid customer key = 2xx, valid employee key = 2xx (FR6: equal access).
- Also tests that `/auth/signup` and `/auth/login` are public.

**KAN4-T12: OpenAPI/Swagger** (NFR: Swagger accurate)
- `OpenApiConfig` (excluded from JaCoCo): info, server `/api/v1`, `ApiKeyAuth` security scheme (header `x-api-key`) and global security requirement, with signup and login marked as no-security.
- `/v3/api-docs` and Swagger UI reachable without a key. Controller annotations from T8/T10 are the spec source.
- Tests: `@SpringBootTest` fetches `/api/v1/v3/api-docs` and asserts: the three auth paths and methods exist; signup/login have no security requirement and `/auth/me` requires `ApiKeyAuth`; response codes 201/400/409, 200/400/401, 200/401 are documented; `AuthResponse` and `User` schemas have the contract fields.

**KAN4-T13: Integration test** (all FRs; testing standards: one `@SpringBootTest` per feature)
- Real context and H2, via MockMvc or `TestRestTemplate` on the `/api/v1` context path:
  - Customer signup -> `profileId` present -> `GET /auth/me` with the returned key.
  - Employee signup -> `profileId` null.
  - Login returns a new key; the old key then gets 401 on `/auth/me`; the new key gets 200.
  - Duplicate username (409), case-sensitive username accepted (`Alice` vs `alice`), wrong password (401), malformed JSON (400).
  - Response bodies and captured logs contain no password or key hash.
  - Customer profile row exists and the user row stores a hash, not the plain key.

**KAN4-T14: Quality gate** (implementation-quality completion contract)
- Run `mvn verify` from `backend/`. Capture measured line and branch coverage (JaCoCo report) and confirm both >= 80%.
- Fix real gaps with tests; never lower the threshold or weaken assertions.
- Record: exact command, result, coverage figures, changed files, residual risks. No lint step (skipped by decision). No branch, commit or PR actions in this plan.

## 2. Dependency Notes

| Task | Needs | Why |
|------|-------|-----|
| T3, T4, T5, T6 | T1 | Need the Maven build, the Spring Boot dependencies and the `com.bankpilot` base package. |
| T7 | T3 | Throws the auth exceptions that the handler maps. |
| T7 | T4 | Reads and writes users and key hashes via `UserRepository`. |
| T7 | T5 | Calls `ProfileService` to auto-create the customer profile in the same transaction. |
| T7 | T6 | Needs the key generator, hasher and BCrypt encoder. |
| T8 | T7 | The controller delegates to `AuthService`; DTOs live with T7. |
| T9 | T3 | Needs `UnauthorizedException` and the handler so the filter's 401 has the contract body. |
| T9 | T7 | Resolves the presented key to a user through `AuthService`. |
| T10 | T8 | Extends `AuthController`. |
| T10 | T9 | Reads the authenticated user the filter put on the request. |
| T11 | T8 | Needs signup/login to obtain valid, replaced and revoked keys. |
| T11 | T9 | Tests the filter's enforcement. |
| T12 | T8 | Documents the signup/login annotations. |
| T12 | T10 | Documents the `/auth/me` annotations. |
| T13 | T10, T11, T12 | Exercises the complete, assembled feature, including the enforcement and Swagger public-path behavior. |
| T14 | T13 | Coverage is only meaningful once all production code and tests exist. |
| T14 | T2 | The documentation edit must be done before sign-off. T2 has no code dependency and can run any time before T14. |
| T2 | none | Pure contract documentation; independent of the implementation. |

Parallelism: after T1, T3/T4/T5/T6 are independent. T2 is independent of everything. T10, T11 and T12 can proceed in parallel once T8 and T9 are done (T12 also needs T10).

## 3. Blocked Tasks

All tasks are done; no tasks remain blocked. The table below records the original dependencies.

| Task | Blocked on | Unblocked when |
|------|-----------|----------------|
| KAN4-T3 | T1 | `backend/pom.xml` and `bankpilot-app` build and the smoke test passes. |
| KAN4-T4 | T1 | Same as T3. |
| KAN4-T5 | T1 | Same as T3. |
| KAN4-T6 | T1 | Same as T3. |
| KAN4-T7 | T3, T4, T5, T6 | Exceptions/handler, `User` repository, `ProfileService` and key/password components all exist. |
| KAN4-T8 | T7 | `AuthService` and the auth DTOs exist. |
| KAN4-T9 | T3, T7 | `UnauthorizedException`/handler and key resolution in `AuthService` exist. |
| KAN4-T10 | T8, T9 | `AuthController` exists and the filter exposes the authenticated user. |
| KAN4-T11 | T8, T9 | Signup/login work and the filter is in place. |
| KAN4-T12 | T8, T10 | All three auth endpoints are annotated. |
| KAN4-T13 | T10, T11, T12 | All endpoints, enforcement and Swagger are done. |
| KAN4-T14 | T13, T2 | The integration test passes and the contract documentation edit is merged into the work. |

## Open Points to Confirm During Implementation

- **Path parameter naming:** the brief writes `{id}` for contracts 02/03, while the YAMLs use `{applicationId}` and `{notificationId}`. The stub in T11 follows the YAML files. The filter is path-agnostic, so this has no functional effect.
- **Unauthenticated unknown paths:** with deny-by-default they return 401, not 404. This follows the accepted "401 takes precedence" assumption.
- **Cross-capability dependency:** `auth` -> `profile.ProfileService` is a deliberate, interface-only dependency inside the single app, justified by the same-transaction requirement. When contract 01 is implemented, T5's slice should be extended, not replaced.
- **Credentials over HTTP:** the contract notes that plain-text passwords are demo-only. No HTTPS is configured by this task.

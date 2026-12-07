---
paths:
  - "backend/*/src/test/java/**/*.java"
---

# Testing Standards (backend modules)

- Minimum 80% line AND branch coverage, enforced by JaCoCo at the Maven `verify` phase (`backend/<module>/pom.xml`). A feature is not done until `mvn verify` passes locally from the module (or `backend/`) — don't claim coverage without running it.
- Use the test layer that matches what's under test, mirroring the existing suite:
  - `@WebMvcTest` — controller + validation behavior.
  - `@DataJpaTest` — repository/persistence behavior.
  - Plain JUnit 5 + Mockito unit tests — service-layer logic.
  - One `@SpringBootTest` integration test per feature — full happy path plus a representative error path through the real application context and test database.
- Every new endpoint needs at minimum: a happy-path test, a missing-mandatory-field test, boundary tests (a valid edge such as a quantity of 0 where 0 is allowed, and an invalid edge such as 0 where a positive value is required), and a malformed-JSON-body test — mirror the existing controller and `GlobalExceptionHandler` tests.
- Test classes live in the same package path as the class under test, under `src/test/java`, named `<ClassUnderTest>Test` (e.g. `ProfileServiceImplTest` for `ProfileServiceImpl`).
- Never weaken assertions, delete tests, or change unrelated production code solely to hit the 80% threshold — fix the real gap instead.

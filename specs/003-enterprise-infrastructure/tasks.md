# Tasks: Enterprise Infrastructure (MVP)

**Input**: Design documents from `/specs/003-enterprise-infrastructure/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/auth-api.yaml

**Tests**: Unit and integration tests included for security-critical components.

**Organization**: Tasks grouped by user story to enable independent implementation and testing.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3, US4, US5)
- Exact file paths included in descriptions

## Path Conventions

This is a single Spring Boot project:
- Source: `src/main/java/com/advansys/legal_ai_assistant/`
- Resources: `src/main/resources/`
- Tests: `src/test/java/com/advansys/legal_ai_assistant/`

---

## Phase 1: Setup (Dependencies & Configuration)

**Purpose**: Add required dependencies and prepare configuration files

- [x] T001 Add jjwt dependencies (jjwt-api, jjwt-impl, jjwt-jackson 0.12.5) to pom.xml
- [x] T002 [P] Add spring-boot-starter-actuator dependency to pom.xml
- [x] T003 [P] Add logstash-logback-encoder 7.4 dependency to pom.xml
- [x] T004 Create security package directory at src/main/java/com/advansys/legal_ai_assistant/security/

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Database schema changes and shared security infrastructure

**⚠️ CRITICAL**: User story implementation cannot begin until these tasks are complete

- [x] T005 Add lockout fields (failed_login_attempts, lockout_end_time, password_updated_at) to User entity in src/main/java/com/advansys/legal_ai_assistant/model/User.java
- [x] T006 Add business methods (isAccountLocked, incrementFailedAttempts, resetFailedAttempts, lockAccount) to User entity
- [x] T007 Create database migration script V3__add_lockout_fields.sql in src/main/resources/db/migration/
- [x] T008 [P] Create JwtConfig.java with @ConfigurationProperties for JWT settings in src/main/java/com/advansys/legal_ai_assistant/config/JwtConfig.java
- [x] T009 Add JWT and actuator configuration to src/main/resources/application.properties

**Checkpoint**: Foundation ready - user story implementation can begin

---

## Phase 3: User Story 1 - Secure Password Storage (Priority: P1) 🎯 MVP

**Goal**: Replace NoOpPasswordEncoder with BCrypt and implement transparent password migration

**Independent Test**: Create user, verify password stored as BCrypt hash. Login with legacy plaintext user, verify migration occurs.

### Tests for User Story 1

- [x] T010 [P] [US1] Create PasswordMigrationTest.java in src/test/java/com/advansys/legal_ai_assistant/security/PasswordMigrationTest.java
- [x] T011 [P] [US1] Create LoginAttemptServiceTest.java in src/test/java/com/advansys/legal_ai_assistant/security/LoginAttemptServiceTest.java

### Implementation for User Story 1

- [x] T012 [US1] Replace NoOpPasswordEncoder with BCryptPasswordEncoder in src/main/java/com/advansys/legal_ai_assistant/config/SecurityConfig.java
- [x] T013 [US1] Create LoginAttemptService.java with in-memory rate limiting (5 attempts, 15-min lockout) in src/main/java/com/advansys/legal_ai_assistant/security/LoginAttemptService.java
- [x] T014 [US1] Add scheduled cleanup method for expired lockouts in LoginAttemptService.java
- [x] T015 [US1] Implement password migration logic in CustomUserDetailsService.java - detect plaintext, rehash on successful login
- [x] T016 [US1] Integrate LoginAttemptService into CustomUserDetailsService.java - check lockout before auth, track failures
- [x] T017 [US1] Update SecurityConfig.java to configure DelegatingPasswordEncoder for migration support

**Checkpoint**: Password hashing and migration working. All new passwords use BCrypt. Legacy users migrated on login.

---

## Phase 4: User Story 2 - Token-Based API Access (Priority: P1)

**Goal**: Implement JWT token authentication for stateless API access

**Independent Test**: POST /api/auth/token with valid credentials returns JWT. Use token in Authorization header to access protected endpoints.

### Tests for User Story 2

- [x] T018 [P] [US2] Create JwtTokenProviderTest.java in src/test/java/com/advansys/legal_ai_assistant/security/JwtTokenProviderTest.java
- [x] T019 [P] [US2] Create AuthenticationIntegrationTest.java in src/test/java/com/advansys/legal_ai_assistant/integration/AuthenticationIntegrationTest.java

### Implementation for User Story 2

- [x] T020 [P] [US2] Create TokenRequest.java record in src/main/java/com/advansys/legal_ai_assistant/dto/TokenRequest.java
- [x] T021 [P] [US2] Create TokenResponse.java record in src/main/java/com/advansys/legal_ai_assistant/dto/TokenResponse.java
- [x] T022 [US2] Create JwtTokenProvider.java with token generation (1-hour expiry) and validation in src/main/java/com/advansys/legal_ai_assistant/security/JwtTokenProvider.java
- [x] T023 [US2] Create JwtAuthenticationFilter.java to extract and validate tokens from Authorization header in src/main/java/com/advansys/legal_ai_assistant/security/JwtAuthenticationFilter.java
- [x] T024 [US2] Add POST /api/auth/token endpoint to AuthController.java in src/main/java/com/advansys/legal_ai_assistant/controller/AuthController.java
- [x] T025 [US2] Update SecurityConfig.java to register JwtAuthenticationFilter and permit /api/auth/token endpoint
- [x] T026 [US2] Add error responses for invalid credentials (401) and locked accounts (423) in AuthController.java

**Checkpoint**: Token authentication working. Can obtain token and use for API calls. Session and token auth both supported.

---

## Phase 5: User Story 3 - Automated Build and Test (Priority: P2)

**Goal**: GitHub Actions CI pipeline that runs tests and builds container images

**Independent Test**: Push code change, verify workflow runs, tests execute, and container image is built on success.

### Implementation for User Story 3

- [x] T027 [US3] Create .github/workflows/ directory structure
- [x] T028 [US3] Create ci.yml GitHub Actions workflow in .github/workflows/ci.yml with build and test jobs
- [x] T029 [US3] Add Java 25 setup and Maven caching to ci.yml
- [x] T030 [US3] Add Docker build step to ci.yml (triggered on main branch only)
- [x] T031 [US3] Configure GitHub Container Registry (ghcr.io) push in ci.yml
- [x] T032 [US3] Add test result reporting and failure notifications to ci.yml

**Checkpoint**: CI pipeline operational. Tests run on every push. Container built on main branch.

---

## Phase 6: User Story 4 - Container-Based Deployment (Priority: P2)

**Goal**: Dockerized application with Docker Compose for local development

**Independent Test**: Run `docker compose up`, verify application starts and is accessible at localhost:8080.

### Implementation for User Story 4

- [x] T033 [P] [US4] Create multi-stage Dockerfile at repository root using Eclipse Temurin 25
- [x] T034 [P] [US4] Update .dockerignore with build artifacts and sensitive files
- [x] T035 [US4] Create docker-compose.yml with app and PostgreSQL services at repository root
- [x] T036 [US4] Create application-docker.properties with Docker-specific configuration in src/main/resources/
- [x] T037 [US4] Add environment variable documentation to docker-compose.yml comments
- [ ] T038 [US4] Test container build and startup locally

**Checkpoint**: Application runs in Docker. Docker Compose provides complete local development environment.

---

## Phase 7: User Story 5 - Basic Health Monitoring (Priority: P3)

**Goal**: Health endpoints for deployment automation and monitoring

**Independent Test**: GET /actuator/health returns UP status with database component details.

### Implementation for User Story 5

- [x] T039 [US5] Configure Actuator endpoints exposure in application.properties (health, info only)
- [x] T040 [US5] Configure health endpoint to show details when authorized
- [x] T041 [P] [US5] Create logback-spring.xml with JSON logging format in src/main/resources/
- [x] T042 [US5] Add MDC filter for correlation ID injection in requests
- [x] T043 [US5] Add health endpoint to permitted paths in SecurityConfig.java
- [ ] T044 [US5] Test health endpoint returns correct status for database up/down scenarios

**Checkpoint**: Health monitoring operational. Structured logs with correlation IDs. Ready for external monitoring integration.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Final validation and documentation

- [ ] T045 [P] Run all unit tests and verify passing
- [ ] T046 [P] Run integration tests with Testcontainers
- [ ] T047 Validate quickstart.md scenarios work end-to-end
- [ ] T048 [P] Security review: verify no plaintext passwords in logs or responses
- [ ] T049 Update README.md with new authentication documentation
- [ ] T050 Final commit and PR preparation

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Setup) ─────────────────────────────────────────────────┐
                                                                 │
Phase 2 (Foundational) ──────────────────────────────────────────┤
         │                                                       │
         ├──► Phase 3 (US1: Password) ──┬──► Phase 8 (Polish)   │
         │                              │                        │
         ├──► Phase 4 (US2: JWT) ───────┤                        │
         │                              │                        │
         ├──► Phase 5 (US3: CI/CD) ─────┤                        │
         │         │                    │                        │
         │         └──► Phase 6 (US4: Docker)                    │
         │                              │                        │
         └──► Phase 7 (US5: Health) ────┘                        │
                                                                 │
                                        All phases complete ◄────┘
```

### User Story Dependencies

| User Story | Depends On | Can Parallel With |
|------------|------------|-------------------|
| US1 (Password) | Foundational | US2, US5 |
| US2 (JWT) | Foundational | US1, US5 |
| US3 (CI/CD) | Foundational | US1, US2, US5 |
| US4 (Docker) | US3 (needs CI for image builds) | US5 |
| US5 (Health) | Foundational | US1, US2, US3 |

### Within Each User Story

1. Tests written first (if included)
2. DTOs/Models before services
3. Services before controllers
4. Core implementation before integration
5. Verify story works independently before moving on

### Parallel Opportunities

**Phase 1 (Setup)**:
- T002, T003 can run in parallel

**Phase 2 (Foundational)**:
- T008 can run in parallel with T005-T007

**Phase 3 (US1)**:
- T010, T011 can run in parallel (tests)

**Phase 4 (US2)**:
- T018, T019 can run in parallel (tests)
- T020, T021 can run in parallel (DTOs)

**Phase 6 (US4)**:
- T033, T034 can run in parallel

**Phase 7 (US5)**:
- T041 can run in parallel with T039-T040

**Phase 8 (Polish)**:
- T045, T046, T048 can run in parallel

---

## Parallel Example: User Stories 1 and 2

Since US1 (Password) and US2 (JWT) are both P1 priority and independent, they can be developed in parallel:

```bash
# Developer A: User Story 1 (Password Security)
Task: T010 - PasswordMigrationTest.java
Task: T011 - LoginAttemptServiceTest.java
Task: T012 - BCryptPasswordEncoder in SecurityConfig
Task: T013 - LoginAttemptService.java
...

# Developer B: User Story 2 (JWT Tokens)
Task: T018 - JwtTokenProviderTest.java
Task: T019 - AuthenticationIntegrationTest.java
Task: T020 - TokenRequest.java
Task: T021 - TokenResponse.java
Task: T022 - JwtTokenProvider.java
...

# Integration point: Both update SecurityConfig.java
# Coordinate on T017 and T025 to avoid conflicts
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001-T004)
2. Complete Phase 2: Foundational (T005-T009)
3. Complete Phase 3: User Story 1 - Password Security (T010-T017)
4. **STOP and VALIDATE**:
   - New users get BCrypt passwords
   - Legacy users migrate on login
   - Rate limiting works (5 attempts → lockout)
5. Deploy/demo if password security is sufficient for initial pilots

### Recommended Delivery Order

1. **Security First**: US1 + US2 (both P1) - Critical for any deployment
2. **Deployment Ready**: US4 (Docker) - Enables consistent deployments
3. **Automation**: US3 (CI/CD) - Prevents regressions
4. **Observability**: US5 (Health) - Production readiness

### Full MVP Completion

```
Week 1: Phase 1-2 (Setup + Foundational)
Week 1: Phase 3-4 (US1 + US2 in parallel) ← Security complete
Week 2: Phase 5-6 (US3 + US4) ← Deployment ready
Week 2: Phase 7-8 (US5 + Polish) ← Production ready
```

---

## Summary

| Phase | User Story | Tasks | Parallel Tasks |
|-------|------------|-------|----------------|
| 1 | Setup | 4 | 2 |
| 2 | Foundational | 5 | 1 |
| 3 | US1: Password (P1) | 8 | 2 |
| 4 | US2: JWT (P1) | 9 | 4 |
| 5 | US3: CI/CD (P2) | 6 | 0 |
| 6 | US4: Docker (P2) | 6 | 2 |
| 7 | US5: Health (P3) | 6 | 1 |
| 8 | Polish | 6 | 3 |
| **Total** | | **50** | **15** |

---

## Notes

- [P] tasks can run in parallel (different files, no dependencies)
- [Story] label maps task to specific user story
- Each user story is independently testable
- Commit after each task or logical group
- Security tasks (US1, US2) should be code-reviewed carefully
- Test JWT token expiry with short expiry time during development

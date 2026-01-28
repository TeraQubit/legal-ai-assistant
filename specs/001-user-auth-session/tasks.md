# Tasks: User Authentication & Session Management

**Input**: Design documents from `/specs/001-user-auth-session/`
**Prerequisites**: plan.md ✓, spec.md ✓, research.md ✓, data-model.md ✓, contracts/ ✓

**Tests**: Included per specification requirement SC-008 (80% code coverage for auth components)

**Organization**: Tasks are grouped by user story to enable independent implementation and testing

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2)
- Include exact file paths in descriptions

---

## Phase 1: Setup (Project Configuration)

**Purpose**: Add Spring Security dependency and configure project structure

- [X] T001 Add spring-boot-starter-security dependency to pom.xml
- [X] T002 [P] Add spring-security-test dependency to pom.xml (scope: test)
- [X] T003 [P] Configure session timeout in src/main/resources/application.properties (server.servlet.session.timeout=30m)

---

## Phase 2: Foundational (Core Auth Infrastructure)

**Purpose**: Core authentication infrastructure that MUST be complete before user story implementation

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Database Schema

- [X] T004 Update docker/postgres/init.sql to create app_users table with default MVP user
- [X] T005 Add userId field to ChatMessage entity in src/main/java/com/advansys/legal_ai_assistant/model/ChatMessage.java

### User Entity & Repository

- [X] T006 [P] Create User entity in src/main/java/com/advansys/legal_ai_assistant/model/User.java
- [X] T007 Create UserRepository interface in src/main/java/com/advansys/legal_ai_assistant/repository/UserRepository.java

### Security Configuration

- [X] T008 Create BCryptPasswordEncoder bean in src/main/java/com/advansys/legal_ai_assistant/config/SecurityConfig.java
- [X] T009 Create CustomUserDetailsService in src/main/java/com/advansys/legal_ai_assistant/service/CustomUserDetailsService.java
- [X] T010 Configure SecurityFilterChain with form login in src/main/java/com/advansys/legal_ai_assistant/config/SecurityConfig.java

### Utility Classes

- [X] T011 [P] Create SessionIdUtils utility class in src/main/java/com/advansys/legal_ai_assistant/util/SessionIdUtils.java
- [X] T012 [P] Create AuthenticationHelper utility for getting current user in src/main/java/com/advansys/legal_ai_assistant/util/AuthenticationHelper.java

**Checkpoint**: Foundation ready - user story implementation can begin

---

## Phase 3: User Story 1 - Login with Default MVP User (Priority: P1) 🎯 MVP

**Goal**: Enable users to log in using default MVP credentials and access the application

**Independent Test**: Enter admin/legal-ai-2024 on login page, verify redirect to chat interface

### Tests for User Story 1

- [X] T013 [P] [US1] Create CustomUserDetailsServiceTest in src/test/java/com/advansys/legal_ai_assistant/service/CustomUserDetailsServiceTest.java
- [X] T014 [P] [US1] Create AuthControllerTest in src/test/java/com/advansys/legal_ai_assistant/controller/AuthControllerTest.java
- [X] T015 [P] [US1] Create AuthIntegrationTest for login flow in src/test/java/com/advansys/legal_ai_assistant/integration/AuthIntegrationTest.java

### Implementation for User Story 1

- [X] T016 [US1] Create login.html Thymeleaf template in src/main/resources/templates/login.html
- [X] T017 [P] [US1] Create login.css styles in src/main/resources/static/css/login.css
- [X] T018 [US1] Create AuthController with login page route in src/main/java/com/advansys/legal_ai_assistant/controller/AuthController.java
- [X] T019 [US1] Add error message display to login.html for failed login attempts
- [X] T020 [US1] Configure redirect to / after successful login in SecurityConfig.java
- [X] T021 [US1] Add authentication success handler to update last_login_at in User entity

**Checkpoint**: User Story 1 complete - users can log in with default credentials

---

## Phase 4: User Story 2 - User-Isolated Session Management (Priority: P1)

**Goal**: Ensure each user's chat sessions and documents are isolated from other users

**Independent Test**: Log in as admin, upload document, send chat - verify data tied to user

### Tests for User Story 2

- [X] T022 [P] [US2] Create SessionDocumentStoreIsolationTest in src/test/java/com/advansys/legal_ai_assistant/service/SessionDocumentStoreIsolationTest.java
- [X] T023 [P] [US2] Create PostgresChatMemoryIsolationTest in src/test/java/com/advansys/legal_ai_assistant/service/PostgresChatMemoryIsolationTest.java

### Implementation for User Story 2

- [X] T024 [US2] Add userId field to SessionDocument model in src/main/java/com/advansys/legal_ai_assistant/model/SessionDocument.java
- [X] T025 [US2] Add userId field to SessionDocumentChunk model in src/main/java/com/advansys/legal_ai_assistant/model/SessionDocumentChunk.java
- [X] T026 [US2] Modify SessionDocumentStore to filter by userId in src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentStore.java
- [X] T027 [US2] Modify PostgresChatMemory to include userId in session key in src/main/java/com/advansys/legal_ai_assistant/service/PostgresChatMemory.java
- [X] T028 [US2] Update ChatController to inject userId into session operations in src/main/java/com/advansys/legal_ai_assistant/controller/ChatController.java
- [X] T029 [US2] Update SessionDocumentController to inject userId into document operations in src/main/java/com/advansys/legal_ai_assistant/controller/SessionDocumentController.java
- [X] T030 [US2] Update SessionDocumentIngestionService to pass userId to document store in src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentIngestionService.java
- [X] T031 [US2] Update SessionDocumentRetrievalService to filter by userId in src/main/java/com/advansys/legal_ai_assistant/service/SessionDocumentRetrievalService.java
- [X] T032 [US2] Update AiChatService to use composite userId:sessionId in src/main/java/com/advansys/legal_ai_assistant/service/AiChatService.java
- [X] T033 [US2] Update AgentOrchestratorService to pass userId context in src/main/java/com/advansys/legal_ai_assistant/service/AgentOrchestratorService.java

**Checkpoint**: User Story 2 complete - all user data is isolated by userId

---

## Phase 5: User Story 3 - Secure Logout (Priority: P2)

**Goal**: Enable users to log out and terminate their session securely

**Independent Test**: Click logout button, verify redirect to login page, verify cannot access protected pages

### Tests for User Story 3

- [X] T034 [P] [US3] Add logout tests to AuthIntegrationTest in src/test/java/com/advansys/legal_ai_assistant/integration/AuthIntegrationTest.java

### Implementation for User Story 3

- [X] T035 [US3] Add logout button to chat.html header in src/main/resources/templates/chat.html
- [X] T036 [US3] Add logout form with CSRF token to chat.html in src/main/resources/templates/chat.html
- [X] T037 [US3] Configure logout handler in SecurityConfig.java with redirect to /login?logout
- [X] T038 [US3] Add logout success message display to login.html
- [X] T039 [US3] Update chat.js to handle session expiry gracefully in src/main/resources/static/js/chat.js

**Checkpoint**: User Story 3 complete - users can securely log out

---

## Phase 6: User Story 4 - Session Persistence (Priority: P2)

**Goal**: Maintain user login state across page refreshes within session timeout

**Independent Test**: Log in, refresh page 10 times, verify still logged in

### Tests for User Story 4

- [X] T040 [P] [US4] Add session persistence tests to AuthIntegrationTest in src/test/java/com/advansys/legal_ai_assistant/integration/AuthIntegrationTest.java

### Implementation for User Story 4

- [X] T041 [US4] Configure session fixation protection in SecurityConfig.java
- [X] T042 [US4] Add /api/auth/status endpoint to AuthController for AJAX session checks in src/main/java/com/advansys/legal_ai_assistant/controller/AuthController.java
- [X] T043 [US4] Add /api/auth/me endpoint to return current user info in src/main/java/com/advansys/legal_ai_assistant/controller/AuthController.java
- [X] T044 [P] [US4] Create AuthStatusResponse DTO in src/main/java/com/advansys/legal_ai_assistant/dto/AuthStatusResponse.java
- [X] T045 [P] [US4] Create UserInfoResponse DTO in src/main/java/com/advansys/legal_ai_assistant/dto/UserInfoResponse.java
- [X] T046 [US4] Update chat.js to check session status on page load in src/main/resources/static/js/chat.js

**Checkpoint**: User Story 4 complete - session persists across refreshes

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final improvements and validation

- [X] T047 [P] Add username display to chat.html header in src/main/resources/templates/chat.html
- [X] T048 [P] Add security logging for login attempts in CustomUserDetailsService
- [ ] T049 Run all unit tests and verify 80% coverage for auth components
- [ ] T050 Run quickstart.md manual testing checklist
- [X] T051 Update ARCHITECTURE.md with authentication layer documentation

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1: Setup ──────────────────────┐
                                     ▼
Phase 2: Foundational ───────────────┼─── BLOCKS ALL USER STORIES
                                     │
         ┌───────────────────────────┼───────────────────────────┐
         ▼                           ▼                           ▼
Phase 3: US1 (Login)         Phase 4: US2 (Isolation)    [Can parallelize]
         │                           │
         └───────────┬───────────────┘
                     ▼
              Phase 5: US3 (Logout)      ← Depends on login working
                     │
                     ▼
              Phase 6: US4 (Persistence) ← Depends on session working
                     │
                     ▼
              Phase 7: Polish
```

### User Story Dependencies

| User Story | Depends On | Can Parallel With |
|------------|------------|-------------------|
| US1 (Login) | Phase 2 only | US2 (different files) |
| US2 (Isolation) | Phase 2 only | US1 (different files) |
| US3 (Logout) | US1 (needs login to test logout) | - |
| US4 (Persistence) | US1 (needs login to test persistence) | US3 (different concerns) |

### Parallel Opportunities per Phase

**Phase 2 (Foundational)**:
```
Parallel: T006 (User entity) || T011 (SessionIdUtils) || T012 (AuthenticationHelper)
```

**Phase 3 (US1 - Login)**:
```
Parallel: T013 || T014 || T015 (all tests)
Parallel: T016 (login.html) || T017 (login.css)
```

**Phase 4 (US2 - Isolation)**:
```
Parallel: T022 || T023 (both isolation tests)
Parallel: T024 (SessionDocument) || T025 (SessionDocumentChunk)
```

**Phase 6 (US4 - Persistence)**:
```
Parallel: T044 (AuthStatusResponse) || T045 (UserInfoResponse)
```

---

## Implementation Strategy

### MVP First (User Stories 1 + 2)

1. Complete Phase 1: Setup (3 tasks)
2. Complete Phase 2: Foundational (9 tasks) - CRITICAL
3. Complete Phase 3: US1 Login (9 tasks)
4. Complete Phase 4: US2 Isolation (12 tasks)
5. **STOP and VALIDATE**: Users can log in, data is isolated
6. Deploy MVP

### Full Feature

7. Complete Phase 5: US3 Logout (6 tasks)
8. Complete Phase 6: US4 Persistence (7 tasks)
9. Complete Phase 7: Polish (5 tasks)
10. Final validation against all acceptance scenarios

---

## Summary

| Phase | Tasks | Parallel Tasks | Story Coverage |
|-------|-------|----------------|----------------|
| Setup | 3 | 2 | Infrastructure |
| Foundational | 9 | 3 | Infrastructure |
| US1 Login | 9 | 4 | P1 |
| US2 Isolation | 12 | 2 | P1 |
| US3 Logout | 6 | 1 | P2 |
| US4 Persistence | 7 | 3 | P2 |
| Polish | 5 | 2 | All |
| **TOTAL** | **51** | **17** | 4 User Stories |

**MVP Scope**: Phases 1-4 (33 tasks) delivers login + isolation
**Full Scope**: All phases (51 tasks) delivers complete auth feature

# Implementation Plan: User Authentication & Session Management

**Branch**: `001-user-auth-session` | **Date**: January 20, 2026 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/001-user-auth-session/spec.md`

## Summary

Implement user authentication with login interface and session management for the Legal AI Assistant. The system will use Spring Security for authentication, with a default MVP user for initial testing. Chat sessions and uploaded documents will be enhanced to include user ownership, ensuring data isolation between users. Legal Agents will only access documents belonging to the authenticated user.

## Technical Context

**Language/Version**: Java 25, Spring Boot 3.5.9
**Primary Dependencies**: Spring Security 6.x, Spring Data JPA, Thymeleaf, Spring AI 1.1.0
**Storage**: PostgreSQL with pgvector extension (existing docker-compose setup)
**Testing**: JUnit 5 with Spring Boot Test, Testcontainers, WireMock
**Target Platform**: Linux server (Docker-based deployment)
**Project Type**: Web application (monolithic Spring Boot with Thymeleaf frontend)
**Performance Goals**: Login within 3 seconds, route protection verification instant
**Constraints**: Session timeout 30 minutes, BCrypt password hashing
**Scale/Scope**: MVP single user initially, architecture supports multi-user expansion

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The constitution template is not customized for this project (placeholders remain). Proceeding with standard Spring Boot best practices:

| Principle | Status | Notes |
|-----------|--------|-------|
| Test-First | ✅ Will Comply | Unit tests required per spec (SC-008: 80% coverage) |
| Separation of Concerns | ✅ Will Comply | Auth layer separate from business logic |
| Single Responsibility | ✅ Will Comply | Dedicated auth service and config |
| Dependency Injection | ✅ Will Comply | Spring IoC for all components |

### Post-Design Re-evaluation (Phase 1 Complete)

| Check | Status | Evidence |
|-------|--------|----------|
| Data Model Complete | ✅ PASS | User entity, schema changes defined in data-model.md |
| API Contracts Defined | ✅ PASS | OpenAPI spec in contracts/auth-api.yaml |
| Testing Guide Ready | ✅ PASS | quickstart.md with manual and automated test scenarios |
| No Constitution Violations | ✅ PASS | Design follows all stated principles |

## Project Structure

### Documentation (this feature)

```text
specs/001-user-auth-session/
├── plan.md              # This file
├── research.md          # Phase 0 output - technology decisions
├── data-model.md        # Phase 1 output - entity definitions
├── quickstart.md        # Phase 1 output - testing guide
├── contracts/           # Phase 1 output - API specifications
│   └── auth-api.yaml    # OpenAPI spec for auth endpoints
└── tasks.md             # Phase 2 output (created by /speckit.tasks)
```

### Source Code (repository root)

```text
src/
├── main/
│   ├── java/com/advansys/legal_ai_assistant/
│   │   ├── config/
│   │   │   └── SecurityConfig.java          # NEW: Spring Security configuration
│   │   ├── controller/
│   │   │   ├── AuthController.java          # NEW: Login/logout endpoints
│   │   │   ├── ChatController.java          # MODIFY: Add @PreAuthorize
│   │   │   └── SessionDocumentController.java # MODIFY: Add user context
│   │   ├── model/
│   │   │   ├── User.java                    # NEW: User entity
│   │   │   ├── SessionDocument.java         # MODIFY: Add userId field
│   │   │   └── ChatMessage.java             # MODIFY: Add userId field
│   │   ├── repository/
│   │   │   └── UserRepository.java          # NEW: User data access
│   │   ├── service/
│   │   │   ├── UserService.java             # NEW: User business logic
│   │   │   ├── CustomUserDetailsService.java # NEW: Spring Security integration
│   │   │   ├── SessionDocumentStore.java    # MODIFY: Filter by userId
│   │   │   ├── AiChatService.java           # MODIFY: Include userId in session
│   │   │   └── PostgresChatMemory.java      # MODIFY: Filter by userId
│   │   └── dto/
│   │       ├── LoginRequest.java            # NEW: Login DTO
│   │       └── LoginResponse.java           # NEW: Login response DTO
│   └── resources/
│       ├── templates/
│       │   ├── login.html                   # NEW: Login page
│       │   └── chat.html                    # MODIFY: Add logout button
│       └── static/
│           ├── css/
│           │   └── login.css                # NEW: Login page styles
│           └── js/
│               └── chat.js                  # MODIFY: Handle auth state
├── test/
│   └── java/com/advansys/legal_ai_assistant/
│       ├── controller/
│       │   └── AuthControllerTest.java      # NEW: Auth endpoint tests
│       ├── service/
│       │   ├── UserServiceTest.java         # NEW: User service tests
│       │   └── CustomUserDetailsServiceTest.java # NEW: Security tests
│       └── integration/
│           └── AuthIntegrationTest.java     # NEW: Full auth flow tests

docker/
└── postgres/
    └── init.sql                             # MODIFY: Add users table
```

**Structure Decision**: Follows existing monolithic Spring Boot structure with clear package separation. Authentication components added to existing packages maintaining consistency with current architecture.

## Complexity Tracking

No constitution violations identified. Implementation follows standard Spring Security patterns.

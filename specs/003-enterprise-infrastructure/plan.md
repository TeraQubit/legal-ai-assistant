# Implementation Plan: Enterprise Infrastructure (MVP)

**Branch**: `003-enterprise-infrastructure` | **Date**: 2026-02-02 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/003-enterprise-infrastructure/spec.md`

## Summary

This feature enhances the existing Legal AI Assistant with essential security improvements and deployment automation for MVP readiness. Key deliverables:

1. **BCrypt Password Hashing** - Replace NoOpPasswordEncoder with BCrypt, including transparent migration for existing users
2. **JWT Token Authentication** - Add stateless token-based API authentication (1-hour expiry)
3. **Login Rate Limiting** - Implement account lockout after 5 failed attempts (15-minute lockout)
4. **CI/CD Pipeline** - GitHub Actions for automated testing and container builds
5. **Docker Deployment** - Containerized deployment with Docker Compose
6. **Health Endpoints** - Spring Boot Actuator health checks with structured logging

## Technical Context

**Language/Version**: Java 25 (existing project uses Java 25 with Spring Boot 3.5.9)
**Primary Dependencies**:
- Spring Boot 3.5.9 (existing)
- Spring Security 6.x (existing, needs enhancement)
- Spring Boot Actuator (add for health endpoints)
- jjwt 0.12.x (add for JWT support)
- BCrypt (included in Spring Security)

**Storage**: PostgreSQL 16 with pgvector (existing)
**Testing**: JUnit 5, Mockito, Testcontainers (existing)
**Target Platform**: Linux server (Docker container)
**Project Type**: Single Spring Boot web application
**Performance Goals**:
- Token validation: <50ms overhead per request
- 50 concurrent users without degradation
- CI pipeline: <10 minutes
- Container startup: <30 seconds

**Constraints**:
- Single-node deployment (no clustering)
- In-memory rate limiting (no Redis)
- GitHub Actions free tier limits

**Scale/Scope**: 5-10 pilot customers, ~50 concurrent users

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

The project constitution is a template without specific rules defined. Applying reasonable defaults:

| Principle | Status | Notes |
|-----------|--------|-------|
| Security First | PASS | BCrypt hashing, JWT tokens, rate limiting address security |
| Test Coverage | PASS | Unit and integration tests planned for all new components |
| Simplicity | PASS | MVP approach - no over-engineering (no Redis, no K8s) |
| Observability | PASS | Health endpoints and structured logging included |

**Gate Status**: PASSED - No violations requiring justification.

## Project Structure

### Documentation (this feature)

```text
specs/003-enterprise-infrastructure/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/           # Phase 1 output
│   └── auth-api.yaml    # Authentication API contract
└── tasks.md             # Phase 2 output (created by /speckit.tasks)
```

### Source Code (repository root)

```text
src/main/java/com/advansys/legal_ai_assistant/
├── config/
│   ├── SecurityConfig.java        # MODIFY: BCrypt + JWT filter chain
│   └── JwtConfig.java             # NEW: JWT configuration properties
├── security/
│   ├── JwtTokenProvider.java      # NEW: Token generation and validation
│   ├── JwtAuthenticationFilter.java # NEW: Request filter for token auth
│   └── LoginAttemptService.java   # NEW: Rate limiting for login attempts
├── model/
│   └── User.java                  # MODIFY: Add lockout fields
├── controller/
│   └── AuthController.java        # MODIFY: Add token endpoint
├── dto/
│   ├── TokenRequest.java          # NEW: Login request for token
│   └── TokenResponse.java         # NEW: Token response
└── service/
    └── CustomUserDetailsService.java # MODIFY: Check lockout status

src/main/resources/
├── application.properties         # MODIFY: Add JWT and actuator config
└── application-docker.properties  # NEW: Docker-specific config

src/test/java/com/advansys/legal_ai_assistant/
├── security/
│   ├── JwtTokenProviderTest.java  # NEW
│   ├── LoginAttemptServiceTest.java # NEW
│   └── PasswordMigrationTest.java # NEW
└── integration/
    └── AuthenticationIntegrationTest.java # NEW

# Root level files
├── Dockerfile                     # NEW: Multi-stage build
├── docker-compose.yml             # NEW: Local development stack
├── .dockerignore                  # MODIFY: Add build artifacts
└── .github/
    └── workflows/
        └── ci.yml                 # NEW: CI/CD pipeline
```

**Structure Decision**: Single project structure maintained. New security components added under `security/` package. Infrastructure files (Dockerfile, CI) added at root.

## Complexity Tracking

> No violations requiring justification. MVP approach maintains simplicity.

## Phase Summary

| Phase | Output | Status |
|-------|--------|--------|
| Phase 0 | research.md | Pending |
| Phase 1 | data-model.md, contracts/, quickstart.md | Pending |
| Phase 2 | tasks.md | Created by /speckit.tasks |

## Implementation Priorities

Based on spec requirements and dependencies:

1. **P1 - Security (Must complete first)**
   - BCrypt password encoder
   - Password migration logic
   - JWT token provider
   - JWT authentication filter
   - Login rate limiting

2. **P2 - CI/CD & Docker**
   - Dockerfile
   - docker-compose.yml
   - GitHub Actions workflow

3. **P3 - Health & Observability**
   - Actuator configuration
   - Health endpoint customization
   - Structured logging setup

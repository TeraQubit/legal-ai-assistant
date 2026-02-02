# Feature Specification: Enterprise Infrastructure (MVP)

**Feature Branch**: `003-enterprise-infrastructure`
**Created**: 2026-02-02
**Status**: Draft
**Input**: User description: "Complete core infrastructure for B2B enterprise MVP - cost-effective approach focusing on essential security and deployment capabilities"

## Clarifications

### Session 2026-02-02

- Q: How long should JWT tokens remain valid before expiry? → A: 1 hour (balanced for typical work sessions)
- Q: Is SSO (OAuth 2.0) needed for MVP? → A: No, defer SSO to post-MVP to reduce complexity
- Q: What rate limiting threshold for failed login attempts? → A: 5 failed attempts triggers 15-minute lockout
- Q: How should plaintext password migration work? → A: Transparent on login (detect, validate, rehash silently)

## Overview

This feature completes the **minimum viable** core infrastructure required for the B2B enterprise MVP. The focus is on essential security improvements (password hashing, JWT tokens) and basic deployment automation while deferring expensive infrastructure components to post-MVP phases.

**Business Context**: B2B enterprise customers require secure authentication and professional deployment practices. However, as an MVP, we prioritize cost-effectiveness over enterprise-scale infrastructure. SSO integration is deferred until enterprise customers specifically require it.

**MVP Philosophy**: Build the minimum infrastructure needed to onboard pilot customers. Scale infrastructure only after validating product-market fit.

## Cost Comparison

| Component | Enterprise Approach | MVP Approach | Savings |
|-----------|--------------------|--------------| --------|
| Container Orchestration | Kubernetes (AKS) | Docker Compose | ~$200/mo |
| Logging | ELK Stack | Structured JSON logs | ~$150/mo |
| Monitoring | Prometheus + Grafana | Built-in health endpoints | ~$75/mo |
| Caching | Redis Cluster | In-memory (Spring Cache) | ~$75/mo |
| API Gateway | Spring Cloud Gateway | Built-in rate limiting | Complexity |
| **Estimated MVP Savings** | | | **~$500/mo** |

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Secure Password Storage (Priority: P1)

As a security-conscious user, I want my password to be securely stored so that even if the database is compromised, my credentials remain protected.

**Why this priority**: Current system uses NoOpPasswordEncoder which is a critical security vulnerability. Must fix before any pilot.

**Independent Test**: Can be fully tested by creating users and verifying passwords are hashed in the database.

**Acceptance Scenarios**:

1. **Given** a user creates an account with a password, **When** the account is saved, **Then** the password is stored as a secure hash (not plaintext)
2. **Given** a user with an existing plaintext password, **When** they next log in, **Then** their password is migrated to secure hash format
3. **Given** a database export, **When** reviewed, **Then** no plaintext passwords are visible

---

### User Story 2 - Token-Based API Access (Priority: P1)

As a developer integrating with the Legal AI Assistant API, I want to authenticate using secure tokens so that I can build integrations without session cookies.

**Why this priority**: API access is essential for B2B integrations. Stateless tokens enable scalable API design.

**Independent Test**: Can be fully tested by obtaining a token and making authenticated API calls.

**Acceptance Scenarios**:

1. **Given** valid user credentials, **When** I request an access token, **Then** I receive a time-limited token for API calls
2. **Given** a valid access token, **When** I make an API request, **Then** the request is authenticated
3. **Given** an expired token, **When** I make an API request, **Then** I receive an authentication error with clear message

---

### User Story 3 - Automated Build and Test (Priority: P2)

As a developer, I want code changes to be automatically tested when pushed so that we catch bugs early and maintain code quality.

**Why this priority**: CI automation prevents regressions and enables confident deployments.

**Independent Test**: Can be fully tested by pushing code and verifying tests run automatically.

**Acceptance Scenarios**:

1. **Given** a code change is pushed, **When** the CI pipeline runs, **Then** all tests execute and results are reported
2. **Given** tests fail, **When** the pipeline completes, **Then** the team is notified of the failure
3. **Given** all tests pass, **When** the build completes, **Then** a deployable container image is created

---

### User Story 4 - Container-Based Deployment (Priority: P2)

As an operations team member, I want to deploy the application using containers so that deployments are consistent and reproducible.

**Why this priority**: Container deployment ensures consistency between development and production environments.

**Independent Test**: Can be fully tested by building and running the container image.

**Acceptance Scenarios**:

1. **Given** a container image exists, **When** I run deployment commands, **Then** the application starts and is accessible
2. **Given** the application is running, **When** I deploy a new version, **Then** the update completes with minimal downtime
3. **Given** environment variables are configured, **When** the container starts, **Then** the application uses the correct configuration

---

### User Story 5 - Basic Health Monitoring (Priority: P3)

As an operations administrator, I want to check if the application and its dependencies are healthy so that I can detect issues quickly.

**Why this priority**: Health endpoints are essential for deployment automation and basic monitoring.

**Independent Test**: Can be fully tested by calling health endpoints and verifying responses.

**Acceptance Scenarios**:

1. **Given** the application is running, **When** I call the health endpoint, **Then** I receive status of all critical components (database, cache, external services)
2. **Given** the database is unavailable, **When** I call the health endpoint, **Then** the response indicates the database is down
3. **Given** a monitoring service, **When** it polls the health endpoint, **Then** it can detect outages and send alerts

---

### Edge Cases

- How does the system handle token refresh when the token is expired? (User receives clear 401 error prompting re-authentication)
- What happens when health check detects database is down? (Health endpoint returns degraded status, application continues serving cached data if possible)
- What happens if a user attempts login with incorrect password multiple times? (Account locked for 15 minutes after 5 failed attempts; user sees clear message with unlock time)

## Requirements *(mandatory)*

### Functional Requirements

**Authentication & Security (P1 - Must Have)**

- **FR-001**: System MUST securely hash all stored passwords using BCrypt or equivalent algorithm
- **FR-002**: System MUST issue time-limited access tokens for API authentication (1-hour expiry)
- **FR-003**: System MUST validate tokens on each API request
- **FR-004**: System MUST transparently migrate existing plaintext passwords to hashed format on successful login (detect plaintext, validate, rehash, save)
- **FR-005**: System MUST lock user account for 15 minutes after 5 consecutive failed login attempts

**Deployment & CI (P2 - Should Have)**

- **FR-006**: System MUST support containerized deployment via Docker
- **FR-007**: System MUST run automated tests on code push via CI pipeline
- **FR-008**: System MUST build container images automatically on successful test runs
- **FR-009**: System MUST support configuration via environment variables

**Health & Observability (P3 - Nice to Have)**

- **FR-010**: System MUST expose health check endpoints for all critical dependencies
- **FR-011**: System MUST log errors and important events in structured format
- **FR-012**: System MUST include correlation IDs in logs for request tracing

### Key Entities

- **User**: Represents an authenticated user; password stored as BCrypt hash
- **Token**: Access token issued to authenticated users; 1-hour expiration; stateless (no server-side storage required)
- **HealthStatus**: Runtime status of system components; includes database, external services connectivity

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: All stored passwords are hashed (zero plaintext passwords in database)
- **SC-002**: API token authentication adds less than 50ms overhead per request
- **SC-003**: System supports 50 concurrent users (MVP target) without performance degradation
- **SC-004**: CI pipeline completes build and test within 10 minutes
- **SC-005**: Container deployment completes within 5 minutes
- **SC-006**: Health endpoints respond within 1 second with accurate status
- **SC-007**: Zero critical security vulnerabilities in authentication flows

## Assumptions

- Single-node Docker deployment is sufficient for MVP (5-10 pilot customers, ~50 concurrent users)
- GitHub Actions free tier provides sufficient CI/CD capacity for MVP
- Built-in Spring Cache (in-memory) is sufficient; Redis deferred to post-MVP if needed
- Structured JSON logs to stdout are sufficient; centralized logging deferred to post-MVP
- Basic health endpoints are sufficient; full observability stack deferred to post-MVP
- Local username/password authentication is sufficient for MVP pilots

## Dependencies

- Existing user authentication system (001-user-auth-session) will be enhanced
- Docker-capable hosting environment (single VM or container service)
- GitHub repository for CI/CD pipeline

## Out of Scope (Deferred to Post-MVP)

- Single Sign-On / OAuth 2.0 (Microsoft Entra ID, Google Workspace) - add when enterprise customers require it
- Refresh tokens (simple re-authentication is acceptable for MVP)
- Token revocation (short token expiry is sufficient for MVP)
- Kubernetes orchestration (Docker Compose sufficient for MVP scale)
- Redis distributed caching (in-memory cache sufficient for single node)
- ELK/Centralized logging (structured stdout logs sufficient for MVP)
- Prometheus/Grafana monitoring (health endpoints sufficient for MVP)
- API Gateway (built-in rate limiting sufficient for MVP)
- Multi-factor authentication (MFA)
- Auto-scaling and high availability

## MVP Infrastructure Cost Estimate

| Component | Service | Est. Monthly Cost |
|-----------|---------|-------------------|
| VM (2 vCPU, 4GB RAM) | Azure/AWS/DigitalOcean | $20-40 |
| PostgreSQL | Managed or self-hosted | $0-25 |
| Container Registry | GitHub/Docker Hub | $0 (free tier) |
| CI/CD | GitHub Actions | $0 (free tier) |
| Domain + SSL | Let's Encrypt | $0-15 |
| **Total MVP** | | **~$20-80/month** |

This lean infrastructure supports 5-10 pilot customers while keeping costs minimal until product-market fit is validated.

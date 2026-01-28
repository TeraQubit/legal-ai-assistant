# Research: User Authentication & Session Management

**Feature**: 001-user-auth-session
**Date**: January 20, 2026
**Purpose**: Resolve technical decisions and clarifications for implementation

## Executive Summary

This document captures research findings for implementing user authentication and session management in the Legal AI Assistant. All decisions align with Spring Boot 3.x best practices and the existing project architecture.

---

## Research Tasks & Findings

### 1. Authentication Framework Selection

**Question**: Which authentication framework to use for Spring Boot 3.x?

**Decision**: Spring Security 6.x (included with Spring Boot 3.5.9)

**Rationale**:
- Native integration with Spring Boot - auto-configuration available
- Industry standard for Java web applications
- Supports session-based authentication (required for Thymeleaf SSR)
- Built-in CSRF protection for form submissions
- Mature, well-documented, actively maintained

**Alternatives Considered**:
- **Custom JWT implementation**: Rejected - overkill for MVP, adds complexity for SSR app
- **Apache Shiro**: Rejected - less Spring integration, smaller community
- **Pac4j**: Rejected - primarily for OAuth/OIDC, not needed for MVP

**Implementation**: Add `spring-boot-starter-security` dependency to pom.xml

---

### 2. Password Hashing Strategy

**Question**: How to securely store user passwords?

**Decision**: BCrypt with strength factor 10 (Spring Security default)

**Rationale**:
- BCrypt is deliberately slow, resistant to brute-force attacks
- Strength factor 10 provides good security/performance balance (~100ms per hash)
- Spring Security provides `BCryptPasswordEncoder` out of the box
- Automatically handles salt generation and storage

**Alternatives Considered**:
- **Argon2**: Rejected - more complex configuration, BCrypt sufficient for MVP
- **PBKDF2**: Rejected - less memory-hard than BCrypt
- **SCrypt**: Rejected - similar to Argon2, adds complexity

**Implementation**: Configure `BCryptPasswordEncoder` bean in SecurityConfig

---

### 3. Session Management Strategy

**Question**: How to manage user sessions for a Thymeleaf-based application?

**Decision**: HTTP Session with Spring Session (server-side sessions)

**Rationale**:
- Native Thymeleaf integration via Spring Security
- Session data stored server-side (more secure than client-side tokens)
- Automatic session tracking via JSESSIONID cookie
- Easy session timeout configuration
- Works with existing `ChatMemory` and `SessionDocumentStore` patterns

**Configuration**:
- Session timeout: 30 minutes (configurable via `server.servlet.session.timeout`)
- Session fixation protection: enabled (default)
- CSRF protection: enabled for form submissions

**Alternatives Considered**:
- **JWT tokens**: Rejected - requires separate auth server, complex refresh handling, not ideal for SSR
- **Redis-backed sessions**: Rejected - adds infrastructure complexity, single-node sufficient for MVP

---

### 4. User Storage Schema

**Question**: How to store user data in PostgreSQL?

**Decision**: New `app_users` table with JPA entity mapping

**Rationale**:
- Leverages existing PostgreSQL + Spring Data JPA infrastructure
- Table named `app_users` to avoid PostgreSQL reserved word `user`
- Minimal schema for MVP: id, username, password_hash, timestamps
- Prepared for future expansion (email, roles, profile data)

**Schema**:
```sql
CREATE TABLE app_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP
);

CREATE INDEX idx_app_users_username ON app_users(username);
```

**Default MVP User**:
- Username: `admin`
- Password: `legal-ai-2024` (hashed with BCrypt)
- Created via database migration or application startup

---

### 5. Session-User Association Strategy

**Question**: How to link existing session-based data (chat, documents) to users?

**Decision**: Composite session identifier pattern: `{userId}:{sessionId}`

**Rationale**:
- Minimal changes to existing `SessionDocumentStore` and `PostgresChatMemory`
- Session ID already used as key - prepend userId for isolation
- Backward compatible - existing session data can be migrated or ignored
- Allows user to have multiple browser sessions (concurrent logins)

**Implementation Pattern**:
```java
// Before: sessionId = "session-1234567-abc"
// After:  sessionId = "user-uuid:session-1234567-abc"

public String buildUserSessionId(String userId, String browserSessionId) {
    return userId + ":" + browserSessionId;
}
```

**Alternatives Considered**:
- **Add userId column to all entities**: Rejected - requires schema migration, more invasive
- **Separate storage per user**: Rejected - complicates queries and cleanup

---

### 6. Login Page Integration

**Question**: How to integrate login page with existing Thymeleaf templates?

**Decision**: New `/login` route with Spring Security form login

**Rationale**:
- Spring Security provides automatic login processing at `/login`
- Form-based authentication works naturally with Thymeleaf
- Redirect to `/` (chat interface) after successful login
- Error handling via URL parameter `?error`

**Flow**:
1. Unauthenticated user visits `/` → redirected to `/login`
2. User submits credentials → Spring Security validates
3. Success → redirect to `/` with authenticated session
4. Failure → redirect to `/login?error` with message

**Logout Flow**:
1. User clicks logout button → POST to `/logout`
2. Spring Security invalidates session
3. Redirect to `/login?logout` with confirmation message

---

### 7. Protected Routes Configuration

**Question**: Which routes need authentication protection?

**Decision**: All routes protected except `/login` and static resources

**Configuration**:
```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/login", "/css/**", "/js/**", "/images/**").permitAll()
    .anyRequest().authenticated()
)
```

**Protected Routes**:
- `/` - Main chat interface
- `/api/chat/**` - Chat API endpoints
- `/api/documents/**` - Document upload/management
- `/admin/**` - Admin document management

---

### 8. Testing Strategy

**Question**: How to test authentication components?

**Decision**: Layered testing approach with Spring Security test support

**Unit Tests**:
- `UserServiceTest` - User CRUD operations
- `CustomUserDetailsServiceTest` - Spring Security integration

**Integration Tests**:
- `AuthIntegrationTest` - Full login/logout flow with MockMvc
- Use `@WithMockUser` for protected endpoint tests
- Use `@WithAnonymousUser` for access denial tests

**Test Utilities**:
- `spring-security-test` for authentication mocking
- Testcontainers for PostgreSQL in integration tests
- `@SpringBootTest` with `@AutoConfigureMockMvc`

---

## Summary of Decisions

| Area | Decision | Dependency/Config |
|------|----------|-------------------|
| Auth Framework | Spring Security 6.x | `spring-boot-starter-security` |
| Password Hashing | BCrypt (strength 10) | `BCryptPasswordEncoder` bean |
| Session Management | HTTP Session | `server.servlet.session.timeout=30m` |
| User Storage | PostgreSQL `app_users` table | JPA Entity + init.sql |
| Session-User Link | Composite ID pattern | `userId:sessionId` |
| Login Integration | Form login at `/login` | Thymeleaf template |
| Route Protection | All except login/static | SecurityConfig |
| Testing | Spring Security Test | `spring-security-test` |

---

## Next Steps

With all research complete, proceed to Phase 1:
1. Create `data-model.md` with entity definitions
2. Create `contracts/auth-api.yaml` with API specifications
3. Create `quickstart.md` with testing guide

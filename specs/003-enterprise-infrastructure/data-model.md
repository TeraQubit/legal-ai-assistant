# Data Model: Enterprise Infrastructure (MVP)

**Feature**: 003-enterprise-infrastructure
**Date**: 2026-02-02

## Entity Changes

### User (Modified)

The existing `User` entity requires additional fields for lockout tracking and password format identification.

#### Current Schema
```sql
CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    last_login_at TIMESTAMP
);
```

#### Updated Schema
```sql
CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    last_login_at TIMESTAMP,
    -- New fields for rate limiting
    failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    lockout_end_time TIMESTAMP,
    -- Password format tracking (optional, for migration monitoring)
    password_updated_at TIMESTAMP
);
```

#### New Fields

| Field | Type | Nullable | Default | Description |
|-------|------|----------|---------|-------------|
| `failed_login_attempts` | INTEGER | NO | 0 | Counter for consecutive failed logins |
| `lockout_end_time` | TIMESTAMP | YES | NULL | When lockout expires (NULL = not locked) |
| `password_updated_at` | TIMESTAMP | YES | NULL | When password was last changed/migrated |

#### Migration Script
```sql
-- V3__add_lockout_fields.sql (Flyway migration)
ALTER TABLE app_users
ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0;

ALTER TABLE app_users
ADD COLUMN lockout_end_time TIMESTAMP;

ALTER TABLE app_users
ADD COLUMN password_updated_at TIMESTAMP;

-- Index for lockout queries
CREATE INDEX idx_users_lockout ON app_users(username, lockout_end_time)
WHERE lockout_end_time IS NOT NULL;
```

### User Entity (Java)

```java
@Entity
@Table(name = "app_users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    // NEW FIELDS
    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "lockout_end_time")
    private LocalDateTime lockoutEndTime;

    @Column(name = "password_updated_at")
    private LocalDateTime passwordUpdatedAt;

    // Business methods
    public boolean isAccountLocked() {
        return lockoutEndTime != null && LocalDateTime.now().isBefore(lockoutEndTime);
    }

    public void incrementFailedAttempts() {
        this.failedLoginAttempts++;
    }

    public void resetFailedAttempts() {
        this.failedLoginAttempts = 0;
        this.lockoutEndTime = null;
    }

    public void lockAccount(Duration duration) {
        this.lockoutEndTime = LocalDateTime.now().plus(duration);
    }
}
```

## New Value Objects

### LoginAttempt (In-Memory Only)

Not persisted - used for in-memory rate limiting tracking.

```java
public record LoginAttempt(
    String username,
    int failedCount,
    Instant firstFailedAt,
    Instant lockoutUntil
) {
    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCKOUT_DURATION = Duration.ofMinutes(15);

    public boolean isLocked() {
        return lockoutUntil != null && Instant.now().isBefore(lockoutUntil);
    }

    public LoginAttempt incrementFailed() {
        int newCount = failedCount + 1;
        Instant newLockout = newCount >= MAX_ATTEMPTS
            ? Instant.now().plus(LOCKOUT_DURATION)
            : null;
        return new LoginAttempt(username, newCount, firstFailedAt, newLockout);
    }
}
```

### TokenClaims (Value Object)

Represents parsed JWT token claims.

```java
public record TokenClaims(
    String username,
    Instant issuedAt,
    Instant expiresAt
) {
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public Duration remainingValidity() {
        return Duration.between(Instant.now(), expiresAt);
    }
}
```

## DTOs

### TokenRequest

```java
public record TokenRequest(
    @NotBlank String username,
    @NotBlank String password
) {}
```

### TokenResponse

```java
public record TokenResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    Instant expiresAt
) {
    public static TokenResponse bearer(String token, Duration validity) {
        return new TokenResponse(
            token,
            "Bearer",
            validity.toSeconds(),
            Instant.now().plus(validity)
        );
    }
}
```

### HealthResponse

```java
public record HealthResponse(
    String status,
    Map<String, ComponentHealth> components,
    Instant timestamp
) {}

public record ComponentHealth(
    String status,
    Map<String, Object> details
) {}
```

## State Transitions

### User Account States

```
                    ┌─────────────────┐
                    │     ACTIVE      │
                    │ (enabled=true,  │
                    │  not locked)    │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              │              │              │
              ▼              ▼              ▼
    ┌─────────────────┐ ┌─────────┐ ┌─────────────────┐
    │ LOGIN_FAILED    │ │ LOCKED  │ │    DISABLED     │
    │ (attempts < 5)  │ │(15 min) │ │ (enabled=false) │
    └────────┬────────┘ └────┬────┘ └─────────────────┘
             │               │
             │  success      │ timeout
             ▼               ▼
    ┌─────────────────┐     │
    │     ACTIVE      │◄────┘
    │ (reset attempts)│
    └─────────────────┘
```

### Transitions

| From | To | Trigger | Action |
|------|----|---------|--------|
| ACTIVE | LOGIN_FAILED | Failed login | Increment `failedLoginAttempts` |
| LOGIN_FAILED | ACTIVE | Successful login | Reset `failedLoginAttempts` |
| LOGIN_FAILED | LOCKED | 5th failed attempt | Set `lockoutEndTime` = now + 15min |
| LOCKED | ACTIVE | Lockout expires | Clear `lockoutEndTime` on next attempt |
| ACTIVE | DISABLED | Admin action | Set `enabled = false` |

## Password Storage Format

### Current (Plaintext - INSECURE)
```
password = "userpassword123"
```

### Target (BCrypt with prefix)
```
password = "{bcrypt}$2a$10$N9qo8uLOickgx2ZMRZoMye..."
```

### Migration Detection Logic
```java
public boolean isPlaintextPassword(String storedPassword) {
    // BCrypt hashes always start with $2a$, $2b$, or $2y$
    // Or with {bcrypt} prefix in Spring Security format
    return !storedPassword.startsWith("{bcrypt}")
        && !storedPassword.startsWith("$2");
}
```

## Validation Rules

### User
- `username`: 3-50 characters, alphanumeric + underscore
- `password`: Minimum 8 characters when setting (stored as hash)
- `failedLoginAttempts`: 0-5 range
- `lockoutEndTime`: Must be in future if set

### TokenRequest
- `username`: Required, non-blank
- `password`: Required, non-blank

### Token
- Expiry: 1 hour from issuance
- Algorithm: HS256
- Required claims: sub, iat, exp

## Indexes

```sql
-- Existing
CREATE UNIQUE INDEX idx_users_username ON app_users(username);

-- New for lockout queries
CREATE INDEX idx_users_lockout ON app_users(username, lockout_end_time)
WHERE lockout_end_time IS NOT NULL;

-- For monitoring password migration progress
CREATE INDEX idx_users_password_updated ON app_users(password_updated_at)
WHERE password_updated_at IS NULL;
```

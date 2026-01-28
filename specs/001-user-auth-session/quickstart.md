# Quickstart: User Authentication & Session Management

**Feature**: 001-user-auth-session
**Date**: January 20, 2026
**Purpose**: Guide for testing the authentication feature after implementation

---

## Prerequisites

Before testing, ensure you have:

1. **Docker & Docker Compose** - For PostgreSQL database
2. **Java 25** - For running the Spring Boot application
3. **Maven** - For building and running tests

---

## Quick Start

### 1. Start the Database

```bash
# From project root
docker compose up -d
```

This starts PostgreSQL with the `app_users` table and default MVP user already created.

### 2. Build the Application

```bash
./mvnw clean compile
```

### 3. Run the Application

```bash
./mvnw spring-boot:run
```

### 4. Access the Application

Open your browser and navigate to:

```
http://localhost:8080
```

You will be redirected to the login page.

---

## Default MVP User

For testing purposes, a default user is pre-configured:

| Field | Value |
|-------|-------|
| Username | `admin` |
| Password | `legal-ai-2024` |

**⚠️ Security Note**: Change these credentials before deploying to production.

---

## Testing the Feature

### Manual Testing Checklist

#### Login Flow (User Story 1)

- [ ] Navigate to `http://localhost:8080` → Redirected to `/login`
- [ ] Enter invalid credentials → Error message displayed
- [ ] Enter valid credentials (`admin` / `legal-ai-2024`) → Redirected to chat interface
- [ ] Verify username displayed in header

#### Session Isolation (User Story 2)

- [ ] Upload a document while logged in
- [ ] Send a chat message
- [ ] Open an incognito window and log in as the same user
- [ ] Verify you can see the same documents and chat history
- [ ] (Future) Log in as a different user → Documents should not be visible

#### Logout Flow (User Story 3)

- [ ] Click the "Logout" button in the header
- [ ] Verify redirect to login page with "Logged out" message
- [ ] Try to access `http://localhost:8080` directly → Redirected to login
- [ ] Press browser back button → Cannot access authenticated pages

#### Session Persistence (User Story 4)

- [ ] Log in successfully
- [ ] Refresh the page (F5)
- [ ] Verify you remain logged in
- [ ] Navigate between pages → Stay authenticated

---

## Running Unit Tests

### Run All Tests

```bash
./mvnw test
```

### Run Authentication Tests Only

```bash
./mvnw test -Dtest="*Auth*,*User*,*Security*"
```

### Run Specific Test Classes

```bash
# Auth controller tests
./mvnw test -Dtest=AuthControllerTest

# User service tests
./mvnw test -Dtest=UserServiceTest

# Integration tests
./mvnw test -Dtest=AuthIntegrationTest
```

### Check Test Coverage

```bash
./mvnw verify -Pcoverage
```

Coverage report will be generated at: `target/site/jacoco/index.html`

**Target**: 80% code coverage for authentication components (per SC-008)

---

## Test Scenarios

### Unit Test Coverage

| Test Class | Scenarios |
|------------|-----------|
| `UserServiceTest` | Create user, find by username, update last login |
| `CustomUserDetailsServiceTest` | Load user by username, handle user not found |
| `AuthControllerTest` | Login page rendering, auth status endpoint |

### Integration Test Coverage

| Test Class | Scenarios |
|------------|-----------|
| `AuthIntegrationTest` | Full login flow, logout flow, protected routes, session persistence |

---

## API Testing with cURL

### Check Auth Status (Anonymous)

```bash
curl -i http://localhost:8080/api/auth/status
# Expected: 401 Unauthorized
```

### Login and Get Session Cookie

```bash
# Get CSRF token first
CSRF=$(curl -s -c cookies.txt http://localhost:8080/login | grep '_csrf' | sed "s/.*value=\"\([^\"]*\)\".*/\1/")

# Login
curl -i -X POST http://localhost:8080/login \
  -b cookies.txt -c cookies.txt \
  -d "username=admin&password=legal-ai-2024&_csrf=$CSRF"
# Expected: 302 Redirect to /
```

### Access Protected Endpoint

```bash
curl -i -b cookies.txt http://localhost:8080/api/auth/me
# Expected: 200 with user info JSON
```

### Logout

```bash
curl -i -X POST http://localhost:8080/logout \
  -b cookies.txt -c cookies.txt \
  -d "_csrf=$CSRF"
# Expected: 302 Redirect to /login?logout
```

---

## Troubleshooting

### "Access Denied" after login

- Clear browser cookies and try again
- Check that CSRF token is being submitted with form

### Database connection errors

- Verify Docker is running: `docker compose ps`
- Check PostgreSQL logs: `docker compose logs postgres`

### Tests failing with "No qualifying bean"

- Ensure `spring-boot-starter-security` is in pom.xml
- Run `./mvnw clean compile` to refresh dependencies

### Session expires too quickly

- Check `application.properties` for `server.servlet.session.timeout`
- Default is 30 minutes

---

## Configuration Reference

### application.properties

```properties
# Session timeout (30 minutes)
server.servlet.session.timeout=30m

# Remember-me (optional, disabled by default)
# security.remember-me.enabled=false
```

### Default User Override (Environment Variables)

```bash
export MVP_USER_PASSWORD=your-secure-password
./mvnw spring-boot:run
```

---

## Next Steps After Testing

1. ✅ All manual tests pass
2. ✅ All unit tests pass (`./mvnw test`)
3. ✅ Coverage ≥ 80% for auth components
4. 🔄 Ready for `/speckit.tasks` to generate implementation tasks

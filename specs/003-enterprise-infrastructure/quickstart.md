# Quickstart: Enterprise Infrastructure (MVP)

**Feature**: 003-enterprise-infrastructure
**Date**: 2026-02-02

This guide covers how to set up, run, and test the enterprise infrastructure features locally.

## Prerequisites

- Java 25 (Eclipse Temurin recommended)
- Docker and Docker Compose
- Maven 3.9+
- Git

## Quick Setup

### 1. Clone and Checkout Branch

```bash
git clone <repository-url>
cd legal-ai-assistant
git checkout 003-enterprise-infrastructure
```

### 2. Start with Docker Compose (Recommended)

```bash
# Start PostgreSQL and the application
docker compose up -d

# View logs
docker compose logs -f app
```

The application will be available at `http://localhost:8080`.

### 3. Alternative: Local Development

```bash
# Start only PostgreSQL
docker compose up -d postgres

# Run the application locally
./mvnw spring-boot:run
```

## Environment Variables

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `JWT_SECRET` | Yes (prod) | dev-secret | JWT signing key (min 256 bits) |
| `JWT_EXPIRATION_MS` | No | 3600000 | Token expiry in milliseconds (1 hour) |
| `SPRING_DATASOURCE_URL` | Yes | - | PostgreSQL connection URL |
| `SPRING_DATASOURCE_USERNAME` | Yes | - | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Yes | - | Database password |

### Example .env file

```bash
# .env (for docker compose)
JWT_SECRET=your-256-bit-secret-key-here-make-it-long-enough
POSTGRES_USER=legal_ai
POSTGRES_PASSWORD=local_dev_password
POSTGRES_DB=legal_ai_db
```

## Testing the Features

### 1. Test Password Hashing

Create a user and verify password is hashed:

```bash
# Login with form (existing flow)
curl -X POST http://localhost:8080/login \
  -d "username=testuser&password=testpass" \
  -c cookies.txt

# Check database (password should be BCrypt hash)
docker compose exec postgres psql -U legal_ai -d legal_ai_db \
  -c "SELECT username, password FROM app_users WHERE username='testuser';"
```

Expected: Password starts with `{bcrypt}$2a$` or `$2a$`.

### 2. Test JWT Token Authentication

```bash
# Obtain token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"testpass"}' | jq -r '.accessToken')

echo "Token: $TOKEN"

# Use token for API call
curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/api/auth/me

# Verify token expiry (should fail after 1 hour)
# Or test with invalid token
curl -H "Authorization: Bearer invalid-token" \
  http://localhost:8080/api/auth/me
```

### 3. Test Login Rate Limiting

```bash
# Attempt 5 failed logins
for i in {1..5}; do
  echo "Attempt $i:"
  curl -s -X POST http://localhost:8080/api/auth/token \
    -H "Content-Type: application/json" \
    -d '{"username":"testuser","password":"wrongpassword"}' | jq .
done

# 6th attempt should return 423 Locked
curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"wrongpassword"}' | jq .
```

Expected response on lockout:
```json
{
  "error": "account_locked",
  "message": "Account locked. Try again in 15 minutes.",
  "lockoutEndsAt": "2026-02-02T11:00:00Z"
}
```

### 4. Test Health Endpoints

```bash
# Basic health check
curl http://localhost:8080/actuator/health

# Detailed health (if authenticated)
curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/actuator/health
```

Expected response:
```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "diskSpace": { "status": "UP" }
  }
}
```

### 5. Test Password Migration

If you have existing users with plaintext passwords:

```bash
# Insert test user with plaintext password (simulates legacy data)
docker compose exec postgres psql -U legal_ai -d legal_ai_db \
  -c "INSERT INTO app_users (id, username, password, enabled, created_at)
      VALUES (gen_random_uuid(), 'legacyuser', 'plaintextpass', true, NOW());"

# Login (triggers migration)
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"legacyuser","password":"plaintextpass"}'

# Verify password is now hashed
docker compose exec postgres psql -U legal_ai -d legal_ai_db \
  -c "SELECT username, password FROM app_users WHERE username='legacyuser';"
```

## Running Tests

```bash
# Run all tests
./mvnw verify

# Run only security tests
./mvnw test -Dtest="*Security*,*Jwt*,*Login*"

# Run integration tests (requires Testcontainers/Docker)
./mvnw verify -Pintegration
```

## CI/CD Pipeline

The GitHub Actions workflow runs automatically on push:

```bash
# Trigger manually (if needed)
gh workflow run ci.yml

# View workflow status
gh run list --workflow=ci.yml
```

## Building Docker Image

```bash
# Build locally
docker build -t legal-ai-assistant:local .

# Run the built image
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/legal_ai_db \
  -e SPRING_DATASOURCE_USERNAME=legal_ai \
  -e SPRING_DATASOURCE_PASSWORD=password \
  -e JWT_SECRET=your-secret-key \
  legal-ai-assistant:local
```

## Troubleshooting

### Token Authentication Fails

1. Check JWT_SECRET is set and matches between token creation and validation
2. Verify token hasn't expired (1-hour validity)
3. Check Authorization header format: `Bearer <token>` (with space)

### Account Locked

Wait 15 minutes or reset in database:
```sql
UPDATE app_users
SET failed_login_attempts = 0, lockout_end_time = NULL
WHERE username = 'testuser';
```

### Health Check Shows DOWN

1. Check PostgreSQL is running: `docker compose ps`
2. Check database connectivity: `docker compose logs postgres`
3. Verify connection parameters in application.properties

### Password Migration Not Working

1. Verify user exists with plaintext password
2. Check logs for migration messages
3. Ensure DelegatingPasswordEncoder is configured correctly

## API Reference

See [contracts/auth-api.yaml](./contracts/auth-api.yaml) for full OpenAPI specification.

| Endpoint | Method | Auth | Description |
|----------|--------|------|-------------|
| `/api/auth/token` | POST | None | Get JWT token |
| `/api/auth/status` | GET | Optional | Check auth status |
| `/api/auth/me` | GET | Required | Get current user |
| `/actuator/health` | GET | None | Health check |

## Next Steps

After verifying the features work locally:

1. Configure secrets in GitHub repository settings for CI/CD
2. Set up container registry (ghcr.io) for Docker images
3. Deploy to staging environment
4. Run `/speckit.tasks` to generate implementation tasks

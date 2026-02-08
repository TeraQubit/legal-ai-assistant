# API Authentication Guide

**Authentication methods** — Session-based and JWT token authentication for the Legal AI Assistant API.

---

## Authentication Methods

| Method | Use Case | Storage | Expiration |
|--------|----------|---------|------------|
| **Session-based** | Web applications with cookies | Server-side (PostgreSQL) | 30 minutes |
| **JWT Token** | Mobile apps, third-party integrations, API clients | Client-side | 1 hour (access) / 7 days (refresh) |

---

## Method 1: Session-Based Authentication

**Use Case**: Traditional web applications using cookies

### Login Flow

```
1. POST /login with username/password
2. Server validates credentials
3. Server creates session in database
4. Server returns JSESSIONID cookie (HttpOnly, Secure)
5. Client automatically sends cookie on subsequent requests
6. Server validates session on each request
```

### Example: Login with Form Data

```bash
curl -X POST http://localhost:8080/login \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=john.doe@example.com&password=securePassword123" \
  -c cookies.txt \
  -v
```

**Response** (Set-Cookie header):
```
HTTP/1.1 302 Found
Set-Cookie: JSESSIONID=A1B2C3D4E5F6G7H8I9J0; Path=/; HttpOnly; Secure; SameSite=Strict
Location: /dashboard
```

**Cookie stored in** `cookies.txt`:
```
localhost	FALSE	/	FALSE	0	JSESSIONID	A1B2C3D4E5F6G7H8I9J0
```

---

### Example: Authenticated Request with Session

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -b cookies.txt \
  -d '{
    "message": "What is force majeure?",
    "sessionId": 1
  }'
```

**Response**:
```json
{
  "response": "Force majeure is a contract clause that frees both parties from liability...",
  "agentType": "GENERAL_LEGAL",
  "cached": false,
  "timestamp": "2026-02-08T10:30:00Z"
}
```

---

### Logout

```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -b cookies.txt \
  -v
```

**Response**:
```
HTTP/1.1 200 OK
Set-Cookie: JSESSIONID=; Max-Age=0; Path=/; Expires=Thu, 01 Jan 1970 00:00:00 GMT
```

---

## Method 2: JWT Token Authentication

**Use Case**: API clients, mobile apps, microservices

### Token Flow

```
1. POST /api/auth/token with username/password
2. Server validates credentials
3. Server generates JWT token (access + refresh)
4. Client stores tokens
5. Client includes access token in Authorization header
6. Server validates token signature + expiration
7. When access token expires, use refresh token to get new access token
```

### Example: Obtain JWT Token

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{
    "username": "john.doe@example.com",
    "password": "securePassword123"
  }'
```

**Response**:
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJqb2huLmRvZUBleGFtcGxlLmNvbSIsInJvbGVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MDczOTI0MDAsImV4cCI6MTcwNzM5NjAwMH0.abc123def456...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJqb2huLmRvZUBleGFtcGxlLmNvbSIsImlhdCI6MTcwNzM5MjQwMCwiZXhwIjoxNzA3OTk3MjAwfQ.xyz789...",
  "expiresIn": 3600,
  "tokenType": "Bearer"
}
```

**Token Fields**:
- `accessToken`: Short-lived token for API requests (1 hour)
- `refreshToken`: Long-lived token to obtain new access tokens (7 days)
- `expiresIn`: Access token expiration in seconds
- `tokenType`: Always "Bearer"

---

### Example: Use JWT Token in Request

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "message": "What is force majeure?",
    "sessionId": 1
  }'
```

**Response**: Same as session-based authentication

---

### Example: Refresh Access Token

When access token expires (after 1 hour):

```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz789..."
  }'
```

**Response**:
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.NEW_TOKEN...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz789...",
  "expiresIn": 3600,
  "tokenType": "Bearer"
}
```

---

### JWT Token Structure

**Decoded JWT** (base64 decoded):

**Header**:
```json
{
  "alg": "HS256",
  "typ": "JWT"
}
```

**Payload**:
```json
{
  "sub": "john.doe@example.com",
  "roles": ["ROLE_USER"],
  "iat": 1707392400,
  "exp": 1707396000
}
```

**Signature**: HMACSHA256(header + payload, JWT_SECRET)

**Claims**:
- `sub`: Username (subject)
- `roles`: User roles (ROLE_USER, ROLE_ADMIN)
- `iat`: Issued at timestamp
- `exp`: Expiration timestamp

---

## Check Authentication Status

### Example: Verify Token is Valid

```bash
curl -X GET http://localhost:8080/api/auth/status \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**Response** (authenticated):
```json
{
  "authenticated": true,
  "username": "john.doe@example.com",
  "roles": ["ROLE_USER"],
  "expiresAt": "2026-02-08T11:30:00Z"
}
```

---

### Example: Get Current User Info

```bash
curl -X GET http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**Response**:
```json
{
  "id": 1,
  "username": "john.doe@example.com",
  "email": "john.doe@example.com",
  "roles": ["ROLE_USER"],
  "createdAt": "2026-01-15T10:00:00Z"
}
```

---

## Error Responses

### 401 Unauthorized (Missing/Invalid Token)

**Request**:
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "Test"}'
```

**Response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Authentication required. Please provide valid credentials.",
  "path": "/api/chat"
}
```

---

### 401 Unauthorized (Expired Token)

**Request** (with expired JWT):
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Authorization: Bearer EXPIRED_TOKEN..." \
  -H "Content-Type: application/json" \
  -d '{"message": "Test"}'
```

**Response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "JWT token expired. Please refresh your token.",
  "path": "/api/chat"
}
```

---

### 403 Forbidden (Insufficient Permissions)

**Request** (user trying admin endpoint):
```bash
curl -X DELETE http://localhost:8080/api/admin/users/5 \
  -H "Authorization: Bearer USER_TOKEN..."
```

**Response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 403,
  "error": "Forbidden",
  "message": "Insufficient permissions. ROLE_ADMIN required.",
  "path": "/api/admin/users/5"
}
```

---

### 429 Too Many Requests (Rate Limit)

**Scenario**: User attempts >5 login attempts in 15 minutes

**Request**:
```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username": "john.doe@example.com", "password": "wrong"}'
```

**Response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded. Try again in 15 minutes.",
  "path": "/api/auth/token",
  "retryAfter": 900
}
```

**Headers**:
```
HTTP/1.1 429 Too Many Requests
Retry-After: 900
X-RateLimit-Limit: 5
X-RateLimit-Remaining: 0
X-RateLimit-Reset: 1707393300
```

---

### 423 Locked (Account Locked)

**Scenario**: User account locked after repeated failed login attempts

**Response**:
```json
{
  "timestamp": "2026-02-08T10:30:00Z",
  "status": 423,
  "error": "Locked",
  "message": "Account locked due to multiple failed login attempts. Contact administrator.",
  "path": "/api/auth/token"
}
```

---

## Security Best Practices

### 1. Store Tokens Securely

**❌ Bad** (localStorage, vulnerable to XSS):
```javascript
localStorage.setItem('token', accessToken);
```

**✅ Good** (memory, httpOnly cookie):
```javascript
// Store in memory (React state, Vuex, etc.)
const [token, setToken] = useState(null);

// Or use httpOnly cookie (backend sets it)
```

---

### 2. Always Use HTTPS in Production

```bash
# ❌ Development only
curl http://localhost:8080/api/auth/token

# ✅ Production
curl https://legal-ai.example.com/api/auth/token
```

---

### 3. Refresh Tokens Before Expiration

```javascript
// Refresh token 5 minutes before expiration
const refreshThreshold = 5 * 60 * 1000; // 5 minutes
const timeUntilExpiry = expiresAt - Date.now();

if (timeUntilExpiry < refreshThreshold) {
  refreshAccessToken();
}
```

---

### 4. Handle Token Revocation

**Logout** (invalidate refresh token):
```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"refreshToken": "REFRESH_TOKEN"}'
```

---

## Testing Authentication

### Postman Collection

1. **Obtain Token**:
   - Method: POST
   - URL: `{{baseUrl}}/api/auth/token`
   - Body: `{"username": "...", "password": "..."}`
   - Save `accessToken` to collection variable

2. **Use Token**:
   - Add to Headers: `Authorization: Bearer {{accessToken}}`
   - Enable for all authenticated requests

---

### curl Script (Full Flow)

```bash
#!/bin/bash

# 1. Obtain token
TOKEN_RESPONSE=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username": "john.doe@example.com", "password": "password"}')

ACCESS_TOKEN=$(echo $TOKEN_RESPONSE | jq -r '.accessToken')

# 2. Make authenticated request
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -d '{"message": "What is force majeure?", "sessionId": 1}'
```

---

## Related Documentation

- [API Reference](./reference.md) — Complete endpoint documentation
- [Security Model](../architecture/security-model.md) — Authentication architecture
- [Configuration Reference](../configuration/reference.md) — JWT and session configuration
- [Troubleshooting](../troubleshooting.md) — Common authentication issues

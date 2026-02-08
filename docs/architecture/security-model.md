# Security Model

**Multi-layered security architecture** — JWT authentication, session management, rate limiting, and data encryption.

---

## Security Overview

```mermaid
flowchart TD
    Client([Web Client]) -->|HTTPS| Gateway[API Gateway]
    Gateway -->|JWT/Session| Auth[Authentication Layer]
    
    Auth -->|Valid Token| RateLimit[Rate Limiter]
    Auth -->|Invalid| Reject1[401 Unauthorized]
    
    RateLimit -->|Within Limit| Controller[Controller Layer]
    RateLimit -->|Exceeded| Reject2[429 Too Many Requests]
    
    Controller -->|Authorized| Service[Service Layer]
    Controller -->|Forbidden| Reject3[403 Forbidden]
    
    Service -->|Encrypted| DB[(PostgreSQL<br/>Encrypted at Rest)]
    Service -->|Masked Logs| Logging[Log Sanitization]
    
    Service -->|Secure| LLM[LLM Providers<br/>TLS 1.3]
    
    style Auth fill:#e74c3c,color:#fff
    style RateLimit fill:#f39c12,color:#fff
    style DB fill:#3498db,color:#fff
```

---

## Authentication Strategies

### 1. Session-Based Authentication (Cookie)

**Use Case**: Web application with server-side session management

**Flow**:
```
1. POST /api/auth/login (username, password)
2. Server validates credentials → Creates session in PostgreSQL
3. Server returns JSESSIONID cookie (HttpOnly, Secure, SameSite=Strict)
4. Client sends cookie on subsequent requests
5. Server validates session on each request
```

**Implementation** (SecurityConfig.java):
```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .maximumSessions(3)  // Max 3 concurrent sessions
                .maxSessionsPreventsLogin(false)  // Invalidate oldest
            )
            .formLogin(form -> form
                .loginProcessingUrl("/api/auth/login")
                .successHandler(authenticationSuccessHandler())
            )
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .clearAuthentication(true)
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            )
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            );
        
        return http.build();
    }
}
```

**Session Storage** (PostgreSQL):
```sql
CREATE TABLE spring_session (
    primary_id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    creation_time BIGINT NOT NULL,
    last_access_time BIGINT NOT NULL,
    max_inactive_interval INT NOT NULL,
    expiry_time BIGINT NOT NULL,
    principal_name VARCHAR(100),
    PRIMARY KEY (primary_id)
);

CREATE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
```

**Session Timeout**: 30 minutes (configurable)

---

### 2. JWT Token Authentication (Stateless)

**Use Case**: Mobile apps, third-party integrations, microservices

**Flow**:
```
1. POST /api/auth/token (username, password)
2. Server validates credentials → Generates JWT
3. Server returns JWT (access token + refresh token)
4. Client includes JWT in Authorization header: "Bearer <token>"
5. Server validates JWT signature + expiration on each request
```

**JWT Structure**:
```json
{
  "header": {
    "alg": "HS256",
    "typ": "JWT"
  },
  "payload": {
    "sub": "user123",
    "username": "john.doe@example.com",
    "roles": ["ROLE_USER"],
    "iat": 1704067200,
    "exp": 1704070800
  },
  "signature": "HMACSHA256(...)"
}
```

**Implementation** (JwtAuthenticationFilter.java):
```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                   HttpServletResponse response,
                                   FilterChain filterChain) throws ServletException, IOException {
        // 1. Extract token from Authorization header
        String token = extractTokenFromHeader(request);
        
        if (token != null && jwtTokenProvider.validateToken(token)) {
            // 2. Parse token claims
            Claims claims = jwtTokenProvider.getClaims(token);
            String username = claims.getSubject();
            List<String> roles = claims.get("roles", List.class);
            
            // 3. Create authentication object
            Authentication auth = new UsernamePasswordAuthenticationToken(
                username, 
                null, 
                roles.stream()
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toList())
            );
            
            // 4. Set authentication in context
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        
        filterChain.doFilter(request, response);
    }
}
```

**Token Generation** (JwtTokenProvider.java):
```java
@Component
public class JwtTokenProvider {
    
    @Value("${jwt.secret}")
    private String jwtSecret;
    
    @Value("${jwt.expiration:3600}")  // 1 hour
    private long jwtExpiration;
    
    public String generateToken(Authentication authentication) {
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpiration * 1000);
        
        return Jwts.builder()
            .setSubject(userDetails.getUsername())
            .claim("roles", userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList()))
            .setIssuedAt(now)
            .setExpiration(expiryDate)
            .signWith(SignatureAlgorithm.HS256, jwtSecret)
            .compact();
    }
    
    public boolean validateToken(String token) {
        try {
            Jwts.parser().setSigningKey(jwtSecret).parseClaimsJws(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
```

**Refresh Token Flow**:
```java
@PostMapping("/api/auth/refresh")
public ResponseEntity<TokenResponse> refreshToken(@RequestBody RefreshTokenRequest request) {
    String refreshToken = request.getRefreshToken();
    
    if (jwtTokenProvider.validateToken(refreshToken)) {
        String username = jwtTokenProvider.getUsernameFromToken(refreshToken);
        
        // Generate new access token
        String newAccessToken = jwtTokenProvider.generateAccessToken(username);
        
        return ResponseEntity.ok(new TokenResponse(newAccessToken, refreshToken));
    }
    
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
}
```

**Token Expiration**:
| Token Type | Expiration | Storage |
|------------|------------|---------|
| Access Token | 1 hour | Client memory |
| Refresh Token | 7 days | Client secure storage |

---

## Authentication Comparison

| Feature | Session-Based | JWT-Based |
|---------|---------------|-----------|
| **Statefulness** | Stateful (server stores session) | Stateless (token contains all info) |
| **Storage** | PostgreSQL spring_session table | Client-side (localStorage/memory) |
| **Scalability** | Requires sticky sessions or shared storage | Horizontally scalable |
| **Revocation** | Immediate (delete session) | Delayed (until token expires) |
| **Size** | Small cookie (~50 bytes) | Larger token (~500-1000 bytes) |
| **Security** | HttpOnly cookie (XSS-safe) | Vulnerable to XSS if stored in localStorage |
| **Use Case** | Traditional web apps | APIs, mobile apps, microservices |

**Recommendation**:
- **Web app**: Session-based (better security, simpler revocation)
- **Mobile/API**: JWT-based (stateless, offline validation)

---

## Authorization (Role-Based Access Control)

### User Roles

| Role | Permissions | Description |
|------|-------------|-------------|
| `ROLE_USER` | Read own data, create chats, upload documents | Standard user |
| `ROLE_ADMIN` | Full access, user management, system config | System administrator |
| `ROLE_API` | API access only (no web UI) | Third-party integrations |

### Method-Level Security

```java
@PreAuthorize("hasRole('USER')")
@PostMapping("/api/chat")
public Flux<String> chat(@RequestBody ChatRequest request) {
    // Only authenticated users can chat
}

@PreAuthorize("hasRole('ADMIN')")
@DeleteMapping("/api/users/{id}")
public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
    // Only admins can delete users
}

@PreAuthorize("hasRole('USER') and #sessionId == authentication.principal.sessionId")
@GetMapping("/api/sessions/{sessionId}")
public SessionResponse getSession(@PathVariable Long sessionId) {
    // Users can only access their own sessions
}
```

---

## Rate Limiting

**Purpose**: Prevent abuse, DoS attacks, and excessive LLM costs

### Implementation (Bucket4j + Redis)

```java
@Component
public class RateLimitingFilter extends OncePerRequestFilter {
    
    private final RedisTemplate<String, String> redisTemplate;
    
    @Value("${rate-limit.requests-per-minute:5}")
    private int requestsPerMinute;
    
    @Value("${rate-limit.window-minutes:15}")
    private int windowMinutes;
    
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                   HttpServletResponse response,
                                   FilterChain filterChain) throws ServletException, IOException {
        String username = getAuthenticatedUsername(request);
        
        if (username != null) {
            String rateLimitKey = "rate-limit:" + username;
            
            // Sliding window counter
            long currentCount = redisTemplate.opsForValue().increment(rateLimitKey, 1);
            
            if (currentCount == 1) {
                // First request in window, set expiration
                redisTemplate.expire(rateLimitKey, Duration.ofMinutes(windowMinutes));
            }
            
            if (currentCount > requestsPerMinute) {
                // Rate limit exceeded
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.getWriter().write("{\"error\": \"Rate limit exceeded. Try again later.\"}");
                return;
            }
        }
        
        filterChain.doFilter(request, response);
    }
}
```

**Rate Limits**:
| Endpoint | Rate Limit | Window |
|----------|------------|--------|
| `/api/chat` | 5 requests | 15 minutes |
| `/api/documents/upload` | 10 requests | 60 minutes |
| `/api/auth/login` | 5 requests | 5 minutes |
| `/api/*` (general) | 100 requests | 60 minutes |

**Response Headers**:
```http
X-RateLimit-Limit: 5
X-RateLimit-Remaining: 3
X-RateLimit-Reset: 1704067800
Retry-After: 120
```

---

## Data Encryption

### 1. Encryption at Rest (Database)

**PostgreSQL Transparent Data Encryption (TDE)**:
```bash
# Enable pgcrypto extension
psql -U postgres -d legal_ai_db
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

**Column-Level Encryption** (sensitive fields):
```java
@Entity
public class User {
    @Id
    private Long id;
    
    @Column(columnDefinition = "bytea")
    @Convert(converter = EncryptedStringConverter.class)
    private String apiKey;  // Encrypted in database
}
```

**Encryption Converter**:
```java
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, byte[]> {
    
    @Value("${encryption.key}")
    private String encryptionKey;
    
    @Override
    public byte[] convertToDatabaseColumn(String attribute) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(encryptionKey.getBytes(), "AES");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            return cipher.doFinal(attribute.getBytes());
        } catch (Exception e) {
            throw new RuntimeException("Encryption failed", e);
        }
    }
    
    @Override
    public String convertToEntityAttribute(byte[] dbData) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(encryptionKey.getBytes(), "AES");
            cipher.init(Cipher.DECRYPT_MODE, keySpec);
            return new String(cipher.doFinal(dbData));
        } catch (Exception e) {
            throw new RuntimeException("Decryption failed", e);
        }
    }
}
```

---

### 2. Encryption in Transit (TLS)

**HTTPS Configuration** (application.yml):
```yaml
server:
  port: 8443
  ssl:
    enabled: true
    key-store: classpath:keystore.p12
    key-store-password: ${SSL_KEYSTORE_PASSWORD}
    key-store-type: PKCS12
    key-alias: tomcat
```

**Generate Self-Signed Certificate** (development):
```bash
keytool -genkeypair -alias tomcat -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore keystore.p12 -validity 3650 \
  -dname "CN=localhost, OU=Legal AI, O=Advansys, L=Cairo, ST=Egypt, C=EG"
```

**TLS Version**: TLS 1.3 (minimum TLS 1.2)

---

### 3. Log Sanitization (Sensitive Data Masking)

**Logback Configuration** (logback-spring.xml):
```xml
<configuration>
    <appender name="SANITIZED_CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="ch.qos.logback.core.encoder.LayoutWrappingEncoder">
            <layout class="com.example.logging.SanitizingPatternLayout">
                <pattern>%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n</pattern>
            </layout>
        </encoder>
    </appender>
</configuration>
```

**Custom Sanitizer**:
```java
public class SanitizingPatternLayout extends PatternLayout {
    
    private static final Pattern[] SENSITIVE_PATTERNS = {
        Pattern.compile("password=([^&\\s]+)"),
        Pattern.compile("apiKey=([^&\\s]+)"),
        Pattern.compile("token=([^&\\s]+)"),
        Pattern.compile("Authorization: Bearer ([^\\s]+)"),
        Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Z|a-z]{2,}\\b")  // Email
    };
    
    @Override
    public String doLayout(ILoggingEvent event) {
        String message = super.doLayout(event);
        
        for (Pattern pattern : SENSITIVE_PATTERNS) {
            message = pattern.matcher(message).replaceAll("$1=***REDACTED***");
        }
        
        return message;
    }
}
```

**Example**:
```
Before: User login: username=john.doe@example.com, password=secret123
After:  User login: username=***REDACTED***, password=***REDACTED***
```

---

## CORS Configuration

**Cross-Origin Resource Sharing** for frontend integration:

```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(
                "http://localhost:3000",           // React dev server
                "https://legal-ai.example.com"     // Production frontend
            )
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)                 // Allow cookies
            .maxAge(3600);                          // Preflight cache: 1 hour
    }
}
```

**Production**: Restrict to specific origins (never use `allowedOrigins("*")` with `allowCredentials(true)`)

---

## Security Headers

**Added by Spring Security** (SecurityConfig.java):

```java
http.headers(headers -> headers
    .contentSecurityPolicy(csp -> csp
        .policyDirectives("default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'")
    )
    .referrerPolicy(referrer -> referrer
        .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)
    )
    .permissionsPolicy(permissions -> permissions
        .policy("geolocation=(), microphone=(), camera=()")
    )
);
```

**Response Headers**:
```http
Strict-Transport-Security: max-age=31536000; includeSubDomains
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
X-XSS-Protection: 1; mode=block
Content-Security-Policy: default-src 'self'; script-src 'self' 'unsafe-inline'
Referrer-Policy: strict-origin-when-cross-origin
Permissions-Policy: geolocation=(), microphone=(), camera=()
```

---

## Vulnerability Protection

### 1. SQL Injection Prevention

**Always use parameterized queries**:
```java
// ✅ SAFE: Parameterized query
@Query("SELECT u FROM User u WHERE u.username = :username")
User findByUsername(@Param("username") String username);

// ❌ UNSAFE: String concatenation
@Query("SELECT u FROM User u WHERE u.username = '" + username + "'")
```

---

### 2. XSS Prevention

**Spring Security auto-escapes by default** in Thymeleaf templates:
```html
<!-- Automatically escaped -->
<p th:text="${userInput}"></p>

<!-- Explicitly unescape (dangerous!) -->
<p th:utext="${userInput}"></p>
```

**API responses**: No HTML in JSON (content-type: application/json)

---

### 3. CSRF Protection

**Enabled by default** for session-based auth:
```java
http.csrf(csrf -> csrf
    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
);
```

**JWT-based auth**: CSRF disabled (stateless, no cookies)

---

### 4. Path Traversal Prevention

**File upload validation**:
```java
public String storeFile(MultipartFile file) {
    String filename = StringUtils.cleanPath(file.getOriginalFilename());
    
    // Check for invalid characters
    if (filename.contains("..")) {
        throw new SecurityException("Invalid filename: " + filename);
    }
    
    // Use UUID to prevent directory traversal
    String uniqueFilename = UUID.randomUUID() + "_" + filename;
    Path targetLocation = uploadDir.resolve(uniqueFilename);
    
    Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
    
    return uniqueFilename;
}
```

---

## Security Monitoring

### Security Audit Log

```java
@Aspect
@Component
public class SecurityAuditAspect {
    
    @AfterReturning("@annotation(PreAuthorize)")
    public void logSecurityAccess(JoinPoint joinPoint) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        String method = joinPoint.getSignature().getName();
        
        log.info("Security access: user={}, method={}, timestamp={}", 
            username, method, Instant.now());
    }
    
    @AfterThrowing(pointcut = "@annotation(PreAuthorize)", throwing = "ex")
    public void logSecurityViolation(JoinPoint joinPoint, Exception ex) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "anonymous";
        String method = joinPoint.getSignature().getName();
        
        log.warn("Security violation: user={}, method={}, error={}", 
            username, method, ex.getMessage());
    }
}
```

**Audit Events**:
- User login/logout
- Failed authentication attempts
- Authorization failures
- Rate limit violations
- Suspicious file uploads

---

## Security Checklist

- [x] **Authentication**: JWT + Session-based (dual support)
- [x] **Authorization**: Role-based access control (RBAC)
- [x] **Rate Limiting**: 5 requests/15 minutes for LLM calls
- [x] **Encryption at Rest**: Database column-level encryption
- [x] **Encryption in Transit**: TLS 1.3 (HTTPS)
- [x] **CORS**: Restricted origins in production
- [x] **Security Headers**: CSP, HSTS, X-Frame-Options
- [x] **Input Validation**: Parameterized queries, file upload sanitization
- [x] **Log Sanitization**: Mask passwords, API keys, emails
- [x] **Audit Logging**: Track security events
- [ ] **Penetration Testing**: Scheduled security audits (TODO)
- [ ] **Dependency Scanning**: Automated CVE checks (TODO)

---

## Related Documentation

- [System Overview](./overview.md) — Security layer in architecture
- [Monitoring > Custom Metrics](../monitoring/custom-metrics.md) — Security metrics
- [Configuration Reference](../configuration/reference.md) — Security configuration
- [API Reference](../api/reference.md) — Authentication endpoints

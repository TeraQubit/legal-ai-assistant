# Research: Enterprise Infrastructure (MVP)

**Feature**: 003-enterprise-infrastructure
**Date**: 2026-02-02
**Purpose**: Resolve technical decisions and document best practices for implementation

## 1. BCrypt Password Hashing

### Decision
Use Spring Security's `BCryptPasswordEncoder` with default strength (10 rounds).

### Rationale
- BCrypt is the industry standard for password hashing in Spring applications
- Built into Spring Security - no additional dependencies required
- Default strength of 10 provides good security/performance balance (~100ms hash time)
- Adaptive - can increase strength as hardware improves

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Argon2 | More secure but requires additional dependency; BCrypt sufficient for MVP |
| PBKDF2 | Less resistant to GPU attacks than BCrypt |
| SCrypt | More memory-intensive; BCrypt simpler and well-supported |

### Implementation Notes
```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

## 2. Transparent Password Migration

### Decision
Implement `DelegatingPasswordEncoder` with custom migration logic that detects plaintext passwords and rehashes on successful login.

### Rationale
- Users experience no disruption - migration is invisible
- Gradual migration as users log in naturally
- No batch processing or downtime required
- Spring Security's `DelegatingPasswordEncoder` supports multiple encoders

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Force password reset | Poor UX; users must take action |
| Batch migration | Can't hash without knowing plaintext; would require users to reset |
| Email notification | Unnecessary complexity; transparent is better |

### Implementation Notes
- Detect plaintext by checking if password doesn't start with `{bcrypt}` prefix
- On successful auth with plaintext, rehash and save
- Use `@Transactional` to ensure atomic update

```java
// Detection logic
boolean isPlaintext = !storedPassword.startsWith("{bcrypt}");

// Migration on login success
if (isPlaintext && passwordEncoder.matches(rawPassword, storedPassword)) {
    user.setPassword(passwordEncoder.encode(rawPassword));
    userRepository.save(user);
}
```

## 3. JWT Token Implementation

### Decision
Use `jjwt` library (io.jsonwebtoken) version 0.12.x for JWT generation and validation.

### Rationale
- Most popular JWT library for Java with active maintenance
- Simple API for token creation and parsing
- Supports HS256 (symmetric) which is sufficient for single-service MVP
- Well-documented with Spring Security integration examples

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Spring Security OAuth2 Resource Server | Overkill for MVP; designed for OAuth flows |
| Nimbus JOSE+JWT | More complex API; jjwt simpler for basic needs |
| Auth0 java-jwt | Similar to jjwt but less community adoption |

### Implementation Notes
- Algorithm: HS256 (HMAC-SHA256)
- Token expiry: 1 hour (per clarification)
- Claims: sub (username), iat (issued at), exp (expiration)
- Secret key: Minimum 256 bits, stored in environment variable

```java
// Token generation
String token = Jwts.builder()
    .subject(username)
    .issuedAt(new Date())
    .expiration(new Date(System.currentTimeMillis() + 3600000)) // 1 hour
    .signWith(secretKey)
    .compact();
```

### Dependencies to Add
```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.5</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.5</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.5</version>
    <scope>runtime</scope>
</dependency>
```

## 4. Login Rate Limiting

### Decision
Implement in-memory rate limiting using `ConcurrentHashMap` with automatic cleanup via scheduled task.

### Rationale
- Simple implementation without external dependencies
- Sufficient for single-node MVP deployment
- Meets requirement: 5 failed attempts → 15-minute lockout
- Memory-efficient with periodic cleanup of expired entries

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Redis | Additional infrastructure; overkill for single node |
| Bucket4j | Additional dependency for simple use case |
| Database tracking | Slower; adds DB load for every login attempt |
| Spring Security's built-in | Limited customization |

### Implementation Notes
```java
@Service
public class LoginAttemptService {
    private final Map<String, LoginAttempt> attempts = new ConcurrentHashMap<>();

    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_DURATION_MS = 15 * 60 * 1000; // 15 minutes

    public void loginFailed(String username) { /* increment counter */ }
    public void loginSucceeded(String username) { /* clear counter */ }
    public boolean isBlocked(String username) { /* check lockout */ }

    @Scheduled(fixedRate = 60000) // Every minute
    public void cleanupExpiredLockouts() { /* remove old entries */ }
}
```

## 5. GitHub Actions CI/CD

### Decision
Single workflow file with build, test, and Docker image build stages. Use GitHub Container Registry (ghcr.io) for image storage.

### Rationale
- GitHub Actions free tier: 2,000 minutes/month (sufficient for MVP)
- Native integration with GitHub repository
- ghcr.io provides free container registry for public repos
- Simple YAML configuration

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Jenkins | Self-hosted; additional infrastructure |
| GitLab CI | Would require repo migration |
| CircleCI | Additional service; GitHub Actions sufficient |
| Azure DevOps | More complex; GitHub Actions simpler |

### Implementation Notes
```yaml
# .github/workflows/ci.yml
name: CI
on: [push, pull_request]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '25'
          distribution: 'temurin'
      - run: ./mvnw verify
      - uses: docker/build-push-action@v5
        if: github.ref == 'refs/heads/master'
```

## 6. Docker Configuration

### Decision
Multi-stage Dockerfile with Eclipse Temurin base image. Docker Compose for local development with PostgreSQL.

### Rationale
- Multi-stage build reduces final image size
- Eclipse Temurin is the recommended OpenJDK distribution
- Docker Compose simplifies local development
- Matches production deployment model

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Single-stage build | Larger image size; includes build tools |
| Alpine base | Java 25 not yet available on Alpine |
| Buildpacks | More abstraction; Dockerfile gives more control |

### Implementation Notes
```dockerfile
# Build stage
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY . .
RUN ./mvnw package -DskipTests

# Runtime stage
FROM eclipse-temurin:25-jre
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

## 7. Health Endpoints

### Decision
Use Spring Boot Actuator with selective endpoint exposure. Custom health indicators for database and external services.

### Rationale
- Actuator is the standard for Spring Boot health monitoring
- Selective exposure minimizes security surface
- Custom indicators provide meaningful health status
- Supports both liveness and readiness probes

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Custom health controller | Reinventing the wheel; Actuator is standard |
| Micrometer only | Less comprehensive than Actuator |
| No health endpoints | Required for deployment automation |

### Implementation Notes
```properties
# application.properties
management.endpoints.web.exposure.include=health,info
management.endpoint.health.show-details=when_authorized
management.health.db.enabled=true
```

## 8. Structured Logging

### Decision
Use Logback with JSON layout for structured logging to stdout. Include correlation IDs via MDC.

### Rationale
- Logback is Spring Boot's default logging framework
- JSON format enables future log aggregation
- MDC (Mapped Diagnostic Context) provides request tracing
- stdout logging works with Docker and cloud platforms

### Alternatives Considered
| Alternative | Why Rejected |
|------------|--------------|
| Log4j2 | Logback is default; no benefit to switch |
| ELK Stack | Deferred to post-MVP per spec |
| Plain text logs | Harder to parse for future aggregation |

### Implementation Notes
```xml
<!-- logback-spring.xml -->
<configuration>
    <appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
    </appender>
    <root level="INFO">
        <appender-ref ref="JSON"/>
    </root>
</configuration>
```

### Dependencies to Add
```xml
<dependency>
    <groupId>net.logstash.logback</groupId>
    <artifactId>logstash-logback-encoder</artifactId>
    <version>7.4</version>
</dependency>
```

## Summary of Dependencies to Add

| Dependency | Version | Purpose |
|------------|---------|---------|
| jjwt-api | 0.12.5 | JWT token handling |
| jjwt-impl | 0.12.5 | JWT implementation |
| jjwt-jackson | 0.12.5 | JWT JSON processing |
| spring-boot-starter-actuator | (managed) | Health endpoints |
| logstash-logback-encoder | 7.4 | Structured JSON logging |

## Resolved Clarifications

All technical decisions resolved. No outstanding NEEDS CLARIFICATION items.

# Minimal Setup Guide — App + Database Only

**Estimated Time**: 15 minutes | **Difficulty**: Beginner

This guide provides a lightweight setup with just the core components: Spring Boot application and PostgreSQL database. No Redis caching, no monitoring stack.

**Use this setup when**:
- ⚡ You need fast startup times (< 30 seconds)
- 💻 Your machine has limited resources (< 8GB RAM)
- 🔬 You're doing focused backend development without needing cache/monitoring
- 🐛 You want to debug Redis-independent code paths

**Prerequisites**: [Prerequisites](./prerequisites.md) — Java 25, Maven, PostgreSQL installed

---

## What's Included vs Excluded

| Component | Status | Impact |
|-----------|--------|--------|
| **Spring Boot App** | ✅ Included | Core API server |
| **PostgreSQL** | ✅ Included | Database + pgvector for RAG |
| **Redis** | ❌ Excluded | No distributed caching (slower repeated queries) |
| **Prometheus** | ❌ Excluded | No metrics collection |
| **Grafana** | ❌ Excluded | No dashboard visualization |
| **Loki + Promtail** | ❌ Excluded | No centralized log aggregation |

**Performance Impact**: Without Redis, chat queries and agent calls will be slower on repeated requests (no caching). First-time requests perform the same.

---

## Option 1: Docker Compose (Minimal Profile)

### Step 1: Create Minimal docker-compose.override.yml

Create `docker-compose.override.yml` to disable non-essential services:

```bash
cat > docker-compose.override.yml << 'EOF'
services:
  # Start only app + postgres
  redis:
    profiles:
      - monitoring
  prometheus:
    profiles:
      - monitoring
  grafana:
    profiles:
      - monitoring
  loki:
    profiles:
      - monitoring
  promtail:
    profiles:
      - monitoring

  # Configure app for no Redis
  app:
    environment:
      - SPRING_PROFILES_ACTIVE=no-redis
EOF
```

### Step 2: Configure .env File

```bash
cat > .env << 'EOF'
# JWT Configuration
JWT_SECRET=dev-secret-key-must-be-at-least-32-characters-long-for-hs256-ok

# Database Credentials
POSTGRES_PASSWORD=postgres

# AI Model API Keys (OpenAI required)
OPENAI_API_KEY=sk-your-openai-key-here
ANTHROPIC_API_KEY=
GOOGLE_AI_GEMINI_API_KEY=
EOF
```

### Step 3: Build and Start

```bash
# Build application
./mvnw clean package -DskipTests

# Start only app + postgres (monitoring profile excluded)
docker compose up -d

# Verify only 2 services running
docker compose ps
# Expected: legal-ai-app and legal-ai-postgres only
```

### Step 4: Verify Setup

```bash
# Check health
curl -s http://localhost:8080/actuator/health | jq .

# Should show db UP, redis UNKNOWN (expected)
# {
#   "status": "UP",
#   "components": {
#     "db": { "status": "UP" }
#   }
# }

# Test API
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"legal-ai-2024"}' \
  | jq -r '.accessToken')

curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message":"What is a contract?","sessionId":"test"}'
```

---

## Option 2: Local PostgreSQL + Maven Spring Boot

Run the application directly on your host machine without Docker (except PostgreSQL).

### Step 1: Start PostgreSQL with pgvector

```bash
# Start only PostgreSQL container
docker run -d \
  --name postgres-legal-ai \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_DB=legal_ai \
  -p 5432:5432 \
  ankane/pgvector:v0.5.1

# Verify
docker ps | grep postgres-legal-ai
```

### Step 2: Configure Application Properties

Create `src/main/resources/application-local.properties`:

```properties
# Use local profile (no Redis auto-config)
spring.cache.type=none

# PostgreSQL connection
spring.datasource.url=jdbc:postgresql://localhost:5432/legal_ai
spring.datasource.username=postgres
spring.datasource.password=postgres

# OpenAI API Key (replace with yours)
spring.ai.openai.api-key=${OPENAI_API_KEY}
spring.ai.openai.chat.options.model=gpt-4o

# Disable Redis auto-configuration
spring.data.redis.host=
spring.session.store-type=jdbc

# JWT Secret
jwt.secret=${JWT_SECRET:dev-secret-key-must-be-at-least-32-characters-long-for-hs256-ok}
jwt.expiration=3600000
```

### Step 3: Run Application

```bash
# Set environment variables
export OPENAI_API_KEY=sk-your-key-here
export JWT_SECRET=dev-secret-key-must-be-at-least-32-characters-long-for-hs256-ok

# Run with local profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# Or run compiled JAR
./mvnw clean package -DskipTests
java -jar -Dspring.profiles.active=local target/legal-ai-assistant-*.jar
```

### Step 4: Verify

```bash
# Health check (Redis will show DOWN — expected)
curl http://localhost:8080/actuator/health

# Authenticate
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"legal-ai-2024"}' \
  | jq -r '.accessToken')

# Test API
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message":"Explain breach of contract","sessionId":"local-test"}'
```

---

## Option 3: Embedded H2 Database (No External Dependencies)

**Ultimate minimal setup** — no Docker at all. Uses in-memory H2 database (data lost on restart).

### Step 1: Configure for H2

Create `src/main/resources/application-h2.properties`:

```properties
# H2 in-memory database
spring.datasource.url=jdbc:h2:mem:legal_ai;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

# Disable pgvector (not available in H2)
# Note: RAG functionality will be limited without vector search

# No Redis
spring.cache.type=none
spring.session.store-type=jdbc

# OpenAI
spring.ai.openai.api-key=${OPENAI_API_KEY}
spring.ai.openai.chat.options.model=gpt-4o

# JWT
jwt.secret=${JWT_SECRET:dev-secret-key-must-be-at-least-32-characters-long}
```

### Step 2: Add H2 Dependency (if not present)

Edit `pom.xml` to ensure H2 is available:

```xml
<dependency>
  <groupId>com.h2database</groupId>
  <artifactId>h2</artifactId>
  <scope>runtime</scope>
</dependency>
```

### Step 3: Run

```bash
export OPENAI_API_KEY=sk-your-key
export JWT_SECRET=dev-secret-key-must-be-at-least-32-characters-long

./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

**Limitations**: No pgvector means no semantic search for RAG. Agent routing and chat still work but without document context retrieval.

---

## Adding Components Incrementally

### Add Redis Later

1. Start Redis container:
   ```bash
   docker run -d --name redis-legal-ai -p 6379:6379 redis:7-alpine
   ```

2. Update `application.properties`:
   ```properties
   spring.data.redis.host=localhost
   spring.data.redis.port=6379
   spring.cache.type=redis
   ```

3. Restart application

### Add Monitoring Later

1. Remove `docker-compose.override.yml` (or delete profile restrictions)
2. Start monitoring stack:
   ```bash
   docker compose --profile monitoring up -d prometheus grafana loki promtail
   ```
3. Access Grafana: http://localhost:3000

---

## Performance Comparison

| Setup | Startup Time | Memory Usage | Query Latency (1st) | Query Latency (repeat) |
|-------|--------------|--------------|---------------------|------------------------|
| **Full Stack** | ~60s | ~2GB | ~2-5s | ~200-500ms (cached) |
| **Minimal (App+DB)** | ~30s | ~800MB | ~2-5s | ~2-5s (no cache) |
| **H2 In-Memory** | ~15s | ~600MB | ~2-5s | ~2-5s (no cache) |

**Use case recommendations**:
- **Full Stack**: Production-like local dev, testing caching, dashboard development
- **Minimal (App+DB)**: Backend development, debugging business logic, integration tests
- **H2 In-Memory**: Quick experiments, CI/CD pipelines, unit testing

---

## Troubleshooting

### Cannot connect to PostgreSQL

**Problem**: `org.postgresql.util.PSQLException: Connection refused`

**Solution**:
```bash
# Check PostgreSQL is running
docker ps | grep postgres

# If using Docker Compose
docker compose up -d postgres
docker compose logs postgres

# If using standalone container
docker start postgres-legal-ai
```

### Redis health check fails

**Problem**: Health endpoint shows Redis DOWN in minimal setup

**Expected**: This is normal when `spring.cache.type=none`. Redis health indicator is optional.

**To suppress warning**: Add to `application.properties`:
```properties
management.health.redis.enabled=false
```

### Vector search not working in H2 setup

**Problem**: RAG queries return no context

**Expected**: H2 doesn't support pgvector. Use PostgreSQL + pgvector for full RAG functionality.

**Solution**: Switch to Option 1 or Option 2 (with PostgreSQL).

---

## When to Use Full Setup

Switch to [Local Setup Guide](./local-setup.md) when you need:

- **Redis caching** for realistic performance testing
- **Monitoring dashboards** to visualize metrics
- **Production-like environment** for integration testing
- **Log aggregation** to debug across services

---

## Next Steps

✅ **Minimal setup running** → Explore:
- [Architecture Overview](../architecture/overview.md) — Understand what's under the hood
- [API Reference](../api/reference.md) — Test API endpoints
- [Configuration Reference](../configuration/reference.md) — Tune settings

💡 **Need full features?** → Upgrade to [Full Setup](./local-setup.md) (all 7 services)

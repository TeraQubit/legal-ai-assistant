# Local Setup Guide — Full Environment

**Estimated Time**: 60 minutes | **Difficulty**: Intermediate

This guide walks you through setting up the complete Legal AI Assistant development environment with all services: Application, PostgreSQL, Redis, Prometheus, Grafana, Loki, and Promtail.

**Prerequisites**: Ensure you've completed [Prerequisites](./prerequisites.md) — Java 25, Docker, Docker Compose, Maven installed and verified.

---

## Overview

The full local environment includes:

| Service | Purpose | Port | Access |
|---------|---------|------|--------|
| **App** | Spring Boot API server | 8080 | http://localhost:8080 |
| **PostgreSQL** | Primary database + pgvector | 5432 | jdbc:postgresql://localhost:5432/legal_ai |
| **Redis** | Distributed cache | 6379 | redis://localhost:6379 |
| **Prometheus** | Metrics collection | 9090 | http://localhost:9090 |
| **Grafana** | Metrics visualization | 3000 | http://localhost:3000 (admin/admin) |
| **Loki** | Log aggregation | 3100 | http://localhost:3100 (internal) |
| **Promtail** | Log collection | N/A | (background service) |

---

## Step 1: Clone Repository

```bash
# Clone the repository
git clone https://github.com/advansys/legal-ai-assistant.git
cd legal-ai-assistant

# Verify directory structure
ls -la
# Should see: pom.xml, docker-compose.yml, src/, docs/, etc.
```

---

## Step 2: Configure Environment Variables

Create a `.env` file in the project root with required credentials:

```bash
cat > .env << 'EOF'
# JWT Configuration
JWT_SECRET=dev-secret-key-must-be-at-least-32-characters-long-for-hs256-ok

# Database Credentials
POSTGRES_PASSWORD=postgres

# AI Model API Keys
OPENAI_API_KEY=sk-your-openai-key-here
ANTHROPIC_API_KEY=sk-ant-your-anthropic-key-here
GOOGLE_AI_GEMINI_API_KEY=your-gemini-api-key-here

# Grafana Admin Password
GRAFANA_ADMIN_PASSWORD=admin

# Redis Configuration (optional overrides)
REDIS_PASSWORD=
CACHE_ENV=local
EOF
```

### Required API Keys

| Provider | Get Key From | Required? |
|----------|-------------|-----------|
| **OpenAI** | [platform.openai.com/api-keys](https://platform.openai.com/api-keys) | **Yes** (primary LLM) |
| **Anthropic** | [console.anthropic.com/](https://console.anthropic.com/) | Optional (Claude support) |
| **Google Gemini** | [aistudio.google.com/app/apikey](https://aistudio.google.com/app/apikey) | Optional (Gemini support) |

**Note**: At minimum, you **must** provide `OPENAI_API_KEY`. Claude and Gemini are optional but provide additional PDF extraction strategies and fallback LLMs.

---

## Step 3: Build Application

Build the Spring Boot JAR before starting Docker Compose:

```bash
# Clean and build with tests
./mvnw clean package

# Or skip tests for faster builds
./mvnw clean package -DskipTests

# Verify build success
ls target/*.jar
# Expected: target/legal-ai-assistant-0.0.1-SNAPSHOT.jar
```

**Build time**: ~2-5 minutes (first build downloads dependencies)

---

## Step 4: Start All Services

```bash
# Start all 7 services in detached mode
docker compose up -d

# View startup logs
docker compose logs -f app

# Wait for application startup
# Look for: "Started LegalAiAssistantApplication in X seconds"
```

**Startup time**: ~30-60 seconds

### Verify All Services Started

```bash
docker compose ps
```

Expected output — all 7 services "Up" or "Up (healthy)":

```
NAME                  STATUS
legal-ai-app          Up 2 minutes
legal-ai-grafana      Up 2 minutes
legal-ai-loki         Up 2 minutes
legal-ai-postgres     Up 2 minutes (healthy)
legal-ai-prometheus   Up 2 minutes
legal-ai-promtail     Up 2 minutes
legal-ai-redis        Up 2 minutes (healthy)
```

---

## Step 5: Verify Application Health

### 5.1 Check Health Endpoint

```bash
curl -s http://localhost:8080/actuator/health | jq .
```

Expected response:
```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP"
    },
    "diskSpace": {
      "status": "UP"
    },
    "ping": {
      "status": "UP"
    },
    "redis": {
      "status": "UP",
      "details": {
        "version": "7.x.x"
      }
    }
  }
}
```

### 5.2 Verify Database Connection

```bash
# PostgreSQL should accept connections
docker exec legal-ai-postgres psql -U postgres -d legal_ai -c "SELECT version();"
```

Expected output: PostgreSQL version string

### 5.3 Verify Redis Connection

```bash
# Redis should respond to PING
docker exec legal-ai-redis redis-cli PING
```

Expected output: `PONG`

### 5.4 Verify Prometheus Scraping

```bash
curl -s http://localhost:9090/api/v1/targets | jq '.data.activeTargets[] | {job: .labels.job, health: .health}'
```

Expected output:
```json
{
  "job": "legal-ai-app",
  "health": "up"
}
```

### 5.5 Verify Grafana Access

Open browser: http://localhost:3000
- **Username**: `admin`
- **Password**: `admin` (or value from `GRAFANA_ADMIN_PASSWORD` in `.env`)

You should see the Grafana home page with datasources configured.

---

## Step 6: Test Application

### 6.1 Authenticate and Get Token

```bash
# Obtain JWT token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"legal-ai-2024"}' \
  | jq -r '.accessToken')

echo "JWT Token: $TOKEN"
```

Expected: A JWT token string starting with `eyJ...`

### 6.2 Send Chat Message

```bash
# Send a legal query
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "message": "What is a non-disclosure agreement?",
    "sessionId": "test-session-1"
  }'
```

Expected: Streaming response with LLM-generated answer

### 6.3 Check Cache Stats

```bash
curl -s http://localhost:8080/api/admin/cache/stats \
  -H "Authorization: Bearer $TOKEN" \
  | jq .
```

Expected: JSON with cache metrics (gets, hits, misses, size)

---

## Step 7: Access Monitoring Stack

### Prometheus (Metrics)

- **URL**: http://localhost:9090
- **Usage**: Query raw metrics, view targets
- **Example Query**: `http_server_requests_seconds_count` (request count)

### Grafana (Dashboards)

- **URL**: http://localhost:3000
- **Credentials**: admin / admin
- **Dashboards**:
  - **System Overview** — JVM memory, CPU, threads
  - **Cache Overview** — Redis memory, hit/miss rates
  - **Log Overview** — Error rates, log volume
  - **Application Overview** — Request rates, latency percentiles
  - **LLM Metrics** — LLM call rates, token usage, costs

### Loki (Logs)

- **URL**: http://localhost:3100 (internal — use Grafana Explore)
- **Query via Grafana**: Explore → Select "Loki" datasource → Query `{app="legal-ai-assistant"}`
- **Example Queries**:
  - All logs: `{app="legal-ai-assistant"}`
  - Errors only: `{app="legal-ai-assistant"} |= "ERROR"`
  - By container: `{container="legal-ai-app"}`

See [Monitoring Stack Overview](../monitoring/overview.md) for detailed usage.

---

## Common Operations

### Stop All Services

```bash
docker compose down

# Stop and remove volumes (resets database)
docker compose down -v
```

### Restart Single Service

```bash
# Restart just the application
docker compose restart app

# View logs
docker compose logs -f app
```

### Rebuild Application After Code Changes

```bash
# 1. Stop application container
docker compose stop app

# 2. Rebuild JAR
./mvnw clean package -DskipTests

# 3. Rebuild and restart container
docker compose up -d --build app

# 4. Tail logs
docker compose logs -f app
```

### View Logs

```bash
# All services
docker compose logs -f

# Specific service
docker compose logs -f app

# Last 100 lines
docker compose logs --tail=100 app
```

### Access Database Shell

```bash
# Connect to PostgreSQL
docker exec -it legal-ai-postgres psql -U postgres -d legal_ai

# Example queries
\dt                              # List tables
SELECT COUNT(*) FROM users;      # Check users
\q                               # Exit
```

### Access Redis CLI

```bash
# Connect to Redis
docker exec -it legal-ai-redis redis-cli

# Example commands
KEYS *                           # List all keys
GET cache:legal-ai:chat:*        # Get cache entry
INFO memory                      # Memory usage
```

---

## Troubleshooting

### Port Already in Use

**Problem**: `docker compose up` fails with "port is already allocated"

**Solution**:
```bash
# Find process using port (example: 8080)
lsof -i :8080

# Kill process
kill -9 <PID>

# Or stop conflicting Docker container
docker ps | grep <port>
docker stop <container_id>
```

### PostgreSQL Connection Refused

**Problem**: Application logs show "Connection refused" to PostgreSQL

**Solution**:
```bash
# Check PostgreSQL is running
docker compose ps postgres

# Check logs
docker compose logs postgres

# Restart PostgreSQL
docker compose restart postgres

# Wait for health check
docker compose ps | grep postgres
# Should show "(healthy)"
```

### Redis Connection Timeout

**Problem**: Application logs show "Redis connection timeout"

**Solution**:
```bash
# Verify Redis is running
docker exec legal-ai-redis redis-cli PING
# Should return: PONG

# Check Redis logs
docker compose logs redis

# Restart Redis
docker compose restart redis
```

### Out of Memory

**Problem**: Docker containers crashing with OOM errors

**Solution**:
```bash
# Increase Docker memory limit (Docker Desktop Settings)
# Recommended: 4GB minimum, 8GB preferred

# Or use minimal setup (no monitoring stack)
# See: minimal-setup.md
```

### Grafana Dashboards Not Loading

**Problem**: Grafana shows "No data" in dashboards

**Solution**:
```bash
# Wait 30 seconds for first Prometheus scrape
sleep 30

# Verify Prometheus is scraping
curl -s http://localhost:9090/api/v1/targets | jq '.data.activeTargets[].health'
# Should return: "up"

# Check Grafana datasources
# Open: http://localhost:3000/datasources
# Both Prometheus and Loki should show green checkmark
```

For more troubleshooting, see [Troubleshooting Guide](../troubleshooting.md).

---

## Next Steps

✅ **All services running** → Explore:
- [Architecture Overview](../architecture/overview.md) — Understand system design
- [API Reference](../api/reference.md) — Make API calls with curl examples
- [Monitoring Dashboards](../monitoring/grafana-dashboards.md) — Navigate Grafana dashboards
- [Configuration Reference](../configuration/reference.md) — Customize settings

💡 **Want a faster startup?** → Try [Minimal Setup](./minimal-setup.md) (App + DB only, no Redis, no monitoring)

---

## Summary

| Step | Time | Command |
|------|------|---------|
| 1. Clone repo | 2 min | `git clone <url> && cd legal-ai-assistant` |
| 2. Configure .env | 3 min | `cat > .env` (copy template above) |
| 3. Build | 5 min | `./mvnw clean package` |
| 4. Start services | 1 min | `docker compose up -d` |
| 5. Verify health | 2 min | `curl http://localhost:8080/actuator/health` |
| 6. Test app | 5 min | Authenticate, send chat, check cache |
| 7. Access monitoring | 5 min | Open Grafana, Prometheus |
| **Total** | **~25 min** | (plus ~30s startup wait) |

**Result**: Fully functional local development environment with all 7 services operational and health-checked.

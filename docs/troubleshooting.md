# Troubleshooting Guide

**Common issues and solutions** — Organized by category with symptom → cause → resolution format.

---

## Setup Issues

### 1. Docker Compose Port Conflicts

**Symptom**: Docker Compose fails with "port already allocated" error

```
Error response from daemon: driver failed programming external connectivity 
on endpoint legal-ai-app: Bind for 0.0.0.0:8080 failed: port is already allocated
```

**Causes**:
- Another application using port 8080, 5432, 6379, 9090, 3000, or 3100
- Previous Docker containers still running
- Local PostgreSQL/Redis installation running

**Resolution**:

1. **Check what's using the port**:
```bash
# Linux/macOS
sudo lsof -i :8080

# Windows
netstat -ano | findstr :8080
```

2. **Stop conflicting services**:
```bash
# Stop local PostgreSQL
sudo systemctl stop postgresql

# Stop local Redis
sudo systemctl stop redis

# Kill process by PID
kill -9 <PID>
```

3. **Change ports** in [docker-compose.yml](../docker-compose.yml):
```yaml
services:
  app:
    ports:
      - "8081:8080"  # Change host port 8080 → 8081
```

4. **Clean up old containers**:
```bash
docker-compose down
docker ps -a | grep legal-ai | awk '{print $1}' | xargs docker rm -f
```

---

### 2. PostgreSQL Connection Refused

**Symptom**: Application fails to connect to database

```
org.postgresql.util.PSQLException: Connection to localhost:5432 refused
```

**Causes**:
- PostgreSQL container not running
- Wrong database credentials
- Database container not fully started
- Network configuration issue

**Resolution**:

1. **Check container status**:
```bash
docker-compose ps
# Should show postgres container as "Up"
```

2. **Start PostgreSQL if stopped**:
```bash
docker-compose up -d postgres
```

3. **Check PostgreSQL logs**:
```bash
docker-compose logs postgres
# Look for "database system is ready to accept connections"
```

4. **Verify credentials** match [.env](../.env):
```bash
POSTGRES_DB=legal_ai
POSTGRES_USER=legal_ai_user
POSTGRES_PASSWORD=your-secure-password  # Must match application.properties
```

5. **Test connection manually**:
```bash
docker exec -it postgres psql -U legal_ai_user -d legal_ai
# Should connect without errors
```

6. **Wait for initialization** (first startup takes 10-15 seconds):
```bash
# Watch logs until ready
docker-compose logs -f postgres | grep "ready to accept"
```

7. **Recreate database** (if corrupted):
```bash
docker-compose down -v  # -v removes volumes
docker-compose up -d postgres
```

---

### 3. Redis Connection Timeout

**Symptom**: Application fails to connect to Redis

```
io.lettuce.core.RedisConnectionException: Unable to connect to localhost:6379
```

**Causes**:
- Redis container not started
- Redis authentication mismatch
- Redis taking time to start

**Resolution**:

1. **Check Redis container**:
```bash
docker-compose ps redis
# Should show "Up"
```

2. **Start Redis**:
```bash
docker-compose up -d redis
```

3. **Check Redis logs**:
```bash
docker-compose logs redis
# Look for "Ready to accept connections"
```

4. **Test Redis connection**:
```bash
docker exec -it redis redis-cli
# If password protected:
docker exec -it redis redis-cli -a your-redis-password
# Then test:
PING
# Should return: PONG
```

5. **Verify password** in [.env](../.env):
```bash
REDIS_PASSWORD=your-redis-password  # Must match application.properties
```

6. **Disable authentication** (development only):
```yaml
# docker-compose.yml
services:
  redis:
    command: redis-server --requirepass ""
```

---

### 4. OpenAI API Key Invalid

**Symptom**: LLM calls fail with authentication error

```
com.openai.OpenAIException: Incorrect API key provided
```

**Causes**:
- API key not set or incorrect format
- API key revoked or expired
- API key lacks required permissions

**Resolution**:

1. **Verify API key format** (starts with `sk-`):
```bash
echo $OPENAI_API_KEY
# Should output: sk-...
```

2. **Test API key**:
```bash
curl https://api.openai.com/v1/models \
  -H "Authorization: Bearer $OPENAI_API_KEY"
# Should return list of models
```

3. **Check API key in application**:
```bash
# View environment variable (development only)
docker exec legal-ai-app env | grep OPENAI
```

4. **Regenerate API key**:
   - Go to https://platform.openai.com/api-keys
   - Create new key
   - Update [.env](../.env):
```bash
OPENAI_API_KEY=sk-proj-new-key-here
```

5. **Restart application**:
```bash
docker-compose restart app
```

6. **Check billing** (quota exceeded):
   - Visit https://platform.openai.com/account/billing
   - Verify payment method and usage limits

---

### 5. JWT Secret Too Short

**Symptom**: Application fails to start with JWT error

```
java.lang.IllegalArgumentException: JWT secret must be at least 256 bits
```

**Causes**:
- JWT_SECRET environment variable too short
- JWT_SECRET not base64 encoded or lacks entropy

**Resolution**:

1. **Generate secure secret** (256 bits = 32 bytes = 44 base64 chars):
```bash
# Linux/macOS
openssl rand -base64 32

# Or use Python
python3 -c "import secrets; print(secrets.token_urlsafe(32))"

# Example output:
# 8xK3mP9vB2nQ5wR7tY4uI6oP1aS3dF5gH8jK0lZ2xC4vB6nM9
```

2. **Update .env**:
```bash
JWT_SECRET=8xK3mP9vB2nQ5wR7tY4uI6oP1aS3dF5gH8jK0lZ2xC4vB6nM9
```

3. **Restart application**:
```bash
docker-compose restart app
```

4. **Verify secret length** (must be ≥32 bytes):
```bash
echo -n "$JWT_SECRET" | wc -c
# Should output: 44 or more
```

---

## Runtime Issues

### 6. Out of Memory (JVM Heap)

**Symptom**: Application crashes with OutOfMemoryError

```
java.lang.OutOfMemoryError: Java heap space
```

**Causes**:
- Too many concurrent requests
- Large PDF files (>10MB)
- Memory leak in application
- JVM heap size too small

**Resolution**:

1. **Increase JVM heap** in [docker-compose.yml](../docker-compose.yml):
```yaml
services:
  app:
    environment:
      - JAVA_OPTS=-Xms512m -Xmx2048m  # Change from 1024m to 2048m
```

2. **Monitor memory usage**:
```bash
# Check container memory
docker stats legal-ai-app

# Check JVM memory via Actuator
curl http://localhost:8080/actuator/metrics/jvm.memory.used
```

3. **Reduce memory usage**:
   - Lower [spring.servlet.multipart.max-file-size](../docs/configuration/reference.md) to 5MB
   - Decrease cache sizes in Redis
   - Reduce concurrent thread pool size

4. **Restart application**:
```bash
docker-compose restart app
```

5. **Heap dump analysis** (if memory leak):
```bash
# Enable heap dump on OOM
JAVA_OPTS=-Xmx2048m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp/heapdump.hprof

# Analyze with jhat or VisualVM
docker cp legal-ai-app:/tmp/heapdump.hprof ./
jhat heapdump.hprof
```

---

### 7. File Upload Size Exceeded

**Symptom**: File upload fails with 413 Payload Too Large

```
org.springframework.web.multipart.MaxUploadSizeExceededException: 
Maximum upload size exceeded; nested exception is java.lang.IllegalStateException: 
File size exceeds limit
```

**Causes**:
- PDF file larger than 10MB
- Multipart configuration too restrictive

**Resolution**:

1. **Check file size**:
```bash
ls -lh contract.pdf
# Should show file size
```

2. **Increase upload limit** in [application.properties](../src/main/resources/application.properties):
```properties
# Increase from 10MB to 50MB
spring.servlet.multipart.max-file-size=50MB
spring.servlet.multipart.max-request-size=50MB
```

3. **Nginx reverse proxy** (if using):
```nginx
# /etc/nginx/nginx.conf
http {
    client_max_body_size 50M;
}
```

4. **Restart application**:
```bash
docker-compose restart app
```

5. **Compress large PDFs** (alternative):
```bash
# Linux: Use ghostscript
gs -sDEVICE=pdfwrite -dCompatibilityLevel=1.4 -dPDFSETTINGS=/ebook \
   -dNOPAUSE -dQUIET -dBATCH -sOutputFile=compressed.pdf input.pdf
```

See [Configuration Reference](./configuration/reference.md#file-upload-configuration) for details.

---

### 8. Session Timeout Issues

**Symptom**: User logged out unexpectedly

```
Your session has expired. Please login again.
```

**Causes**:
- Session timeout too short (default: 30 minutes)
- Redis session store cleared
- User inactive for extended period

**Resolution**:

1. **Increase session timeout** in [application.properties](../src/main/resources/application.properties):
```properties
# Change from 30 minutes to 2 hours
server.servlet.session.timeout=7200s
```

2. **Check Redis session persistence**:
```bash
docker exec -it redis redis-cli
KEYS spring:session:sessions:*
# Should show active sessions
```

3. **Verify session store** configuration:
```properties
spring.session.store-type=redis  # Must be redis for persistence
spring.session.redis.namespace=spring:session
```

4. **Restart application** (preserves sessions in Redis):
```bash
docker-compose restart app
```

5. **Client-side keep-alive** (optional):
```javascript
// Ping every 10 minutes to keep session alive
setInterval(() => {
  fetch('/api/auth/status').catch(() => {});
}, 10 * 60 * 1000);
```

---

### 9. Login Rate Limit Lockout

**Symptom**: Cannot login after multiple failed attempts

```
{
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded. Try again in 15 minutes."
}
```

**Causes**:
- More than 5 failed login attempts in 15 minutes
- Forgot password and retried multiple times
- Automated attack triggering rate limit

**Resolution**:

**Option 1**: **Wait 15 minutes**

**Option 2**: **Clear rate limit key** (admin only):
```bash
# Connect to Redis
docker exec -it redis redis-cli -a your-redis-password

# Find user's rate limit key
KEYS rate_limit:auth:*

# Delete specific user's rate limit
DEL rate_limit:auth:john.doe@example.com

# Or clear all rate limits
KEYS rate_limit:* | xargs redis-cli DEL
```

**Option 3**: **Adjust rate limits** in [application.properties](../src/main/resources/application.properties):
```properties
# Increase from 5 to 10 attempts
rate-limit.auth.requests-per-minute=10
rate-limit.auth.window-minutes=15
```

**Prevention**:
- Use strong passwords to avoid lockouts
- Implement password reset functionality
- Use account recovery email

---

## Monitoring Issues

### 10. Grafana Dashboards Not Loading

**Symptom**: Grafana shows "No data" or "N/A" in panels

**Causes**:
- Prometheus datasource not configured
- Prometheus not scraping metrics
- Wrong query syntax

**Resolution**:

1. **Check Grafana datasource**:
   - Open http://localhost:3000
   - Go to Configuration → Data Sources
   - Verify Prometheus datasource exists: `http://prometheus:9090`
   - Click "Save & Test" → Should show "Data source is working"

2. **Verify Prometheus scraping**:
   - Open http://localhost:9090
   - Go to Status → Targets
   - `legal-ai-app` target should be "UP"
   - If "DOWN", check app health: http://localhost:8080/actuator/health

3. **Test query in Prometheus**:
```promql
# Should return data
rate(http_server_requests_seconds_count[5m])
```

4. **Check application metrics endpoint**:
```bash
curl http://localhost:8080/actuator/prometheus
# Should return metrics in Prometheus format
```

5. **Restart monitoring stack**:
```bash
docker-compose restart prometheus grafana
```

6. **Check Grafana logs**:
```bash
docker-compose logs grafana | grep -i error
```

---

### 11. Prometheus Not Scraping Metrics

**Symptom**: Prometheus targets page shows legal-ai-app as "DOWN"

**Causes**:
- Application not exposing /actuator/prometheus
- Network configuration issue
- Firewall blocking scrape

**Resolution**:

1. **Verify metrics endpoint accessible**:
```bash
# From host
curl http://localhost:8080/actuator/prometheus

# From Prometheus container
docker exec prometheus wget -O- http://app:8080/actuator/prometheus
```

2. **Check Prometheus config** [docker/prometheus/prometheus.yml](../docker/prometheus/prometheus.yml):
```yaml
scrape_configs:
  - job_name: 'legal-ai-app'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['app:8080']  # Use service name, not localhost
```

3. **Verify Prometheus logs**:
```bash
docker-compose logs prometheus | grep -i error
# Look for connection errors
```

4. **Check network connectivity**:
```bash
docker exec prometheus ping app
# Should respond
```

5. **Reload Prometheus config**:
```bash
docker-compose exec prometheus kill -HUP 1
# Or restart
docker-compose restart prometheus
```

6. **Check application.properties**:
```properties
management.endpoints.web.exposure.include=health,info,prometheus,metrics
management.metrics.export.prometheus.enabled=true
```

---

### 12. Loki Logs Not Appearing

**Symptom**: Grafana Explore shows no logs from Loki

**Causes**:
- Promtail not running
- Promtail not tailing Docker logs
- Loki ingestion issues
- Log format not JSON

**Resolution**:

1. **Check Promtail status**:
```bash
docker-compose ps promtail
# Should be "Up"
```

2. **Verify Promtail logs**:
```bash
docker-compose logs promtail | grep -i error
# Look for file access or parsing errors
```

3. **Check Promtail positions** (tracks what's been read):
```bash
docker exec promtail cat /tmp/positions.yaml
# Should show position offsets for each log file
```

4. **Test Loki endpoint**:
```bash
# Check Loki health
curl http://localhost:3100/ready
# Should return "ready"

# Check Loki metrics
curl http://localhost:3100/metrics | grep loki_ingester_streams_created_total
```

5. **Verify application logging format** (must be JSON):
```xml
<!-- src/main/resources/logback-spring.xml -->
<encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
```

6. **Query Loki directly**:
```bash
curl -G -s "http://localhost:3100/loki/api/v1/query" \
  --data-urlencode 'query={job="docker"}' \
  --data-urlencode 'limit=10'
```

7. **Restart Promtail**:
```bash
docker-compose restart promtail
```

---

## Performance Issues

### 13. Slow Chat Responses

**Symptom**: Chat responses take >10 seconds

**Causes**:
- LLM provider latency
- Large RAG context retrieval
- Cache misses
- Database slow queries

**Resolution**:

1. **Check LLM latency** in Grafana:
```promql
# Average LLM call duration by agent
histogram_quantile(0.95, rate(llm_call_duration_seconds_bucket[5m]))
```

2. **Monitor cache hit rate**:
```promql
# Should be >50%
sum(rate(cache_gets_total{result="hit"}[5m])) / 
sum(rate(cache_gets_total[5m]))
```

3. **Optimize RAG retrieval** in [application.properties](../src/main/resources/application.properties):
```properties
# Reduce retrieval count from 5 to 3
rag.retrieval.top-k=3
# Increase similarity threshold from 0.7 to 0.8
rag.retrieval.similarity-threshold=0.8
```

4. **Use faster LLM model**:
```properties
# Change from gpt-4 to gpt-3.5-turbo (10x faster)
llm.openai.model=gpt-3.5-turbo
```

5. **Enable request caching**:
```properties
# Increase cache TTL to 24 hours
cache.llm.ttl=86400000
```

6. **Check database performance**:
```sql
-- Find slow queries
SELECT query, mean_exec_time, calls
FROM pg_stat_statements
WHERE mean_exec_time > 1000  -- 1 second
ORDER BY mean_exec_time DESC
LIMIT 10;
```

See [Monitoring Guide](./monitoring/prometheus-queries.md) for performance queries.

---

### 14. High Memory Usage

**Symptom**: Memory usage steadily increases over time

**Causes**:
- Cache growth unbounded
- Memory leak
- Too many concurrent sessions

**Resolution**:

1. **Monitor memory trends** in Grafana:
```promql
# JVM heap usage
jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}
```

2. **Check cache sizes**:
```bash
docker exec redis redis-cli
# Get cache sizes
INFO memory
# Check keyspace
DBSIZE
```

3. **Set cache eviction** in [redis.conf](../docker-compose.yml):
```properties
# Redis LRU eviction when memory limit reached
maxmemory 512mb
maxmemory-policy allkeys-lru
```

4. **Reduce cache TTL**:
```properties
# Decrease from 24h to 1h
cache.llm.ttl=3600000
```

5. **Clear old sessions**:
```bash
docker exec redis redis-cli
# Find expired sessions
KEYS spring:session:sessions:*
# Clear manually if needed
DEL spring:session:sessions:expired-session-id
```

6. **Enable garbage collection logging**:
```yaml
# docker-compose.yml
services:
  app:
    environment:
      - JAVA_OPTS=-Xmx1024m -XX:+PrintGCDetails -XX:+PrintGCDateStamps
```

---

## Database Issues

### 15. pgvector Extension Missing

**Symptom**: Application fails with "pgvector extension not found"

```
org.postgresql.util.PSQLException: ERROR: type "vector" does not exist
```

**Causes**:
- pgvector extension not installed
- Extension not enabled in database

**Resolution**:

1. **Check extension installed**:
```bash
docker exec postgres psql -U legal_ai_user -d legal_ai -c "\dx"
# Should list "vector" extension
```

2. **Enable extension** (if not enabled):
```bash
docker exec postgres psql -U legal_ai_user -d legal_ai -c "CREATE EXTENSION IF NOT EXISTS vector;"
```

3. **Verify extension version**:
```bash
docker exec postgres psql -U legal_ai_user -d legal_ai -c "SELECT * FROM pg_extension WHERE extname = 'vector';"
```

4. **Recreate database** (if corrupted):
```bash
docker-compose down -v
docker-compose up -d postgres
# Wait for init.sql to run (creates extension automatically)
```

5. **Check init.sql** [docker/postgres/init.sql](../docker/postgres/init.sql):
```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

---

### 16. Database Connection Pool Exhausted

**Symptom**: Application throws "connection pool exhausted" error

```
com.zaxxer.hikari.pool.HikariPool$PoolInitializationException: 
Failed to initialize pool: Connection is not available, request timed out after 30000ms
```

**Causes**:
- Too many concurrent requests
- Slow queries holding connections
- Connection leaks (not closed properly)

**Resolution**:

1. **Monitor active connections** in Grafana:
```promql
# Current active connections
hikaricp_connections_active{pool="legal-ai-pool"}

# Should be < hikaricp_connections_max (default: 10)
```

2. **Increase pool size** in [application.properties](../src/main/resources/application.properties):
```properties
# Increase from 10 to 20
spring.datasource.hikari.maximum-pool-size=20
```

3. **Check for slow queries**:
```bash
docker exec postgres psql -U legal_ai_user -d legal_ai -c "
SELECT pid, usename, application_name, client_addr, state, query, query_start 
FROM pg_stat_activity 
WHERE state != 'idle' 
AND query_start < NOW() - INTERVAL '30 seconds';
"
```

4. **Kill long-running queries** (admin only):
```sql
SELECT pg_terminate_backend(pid) 
FROM pg_stat_activity 
WHERE state = 'active' AND query_start < NOW() - INTERVAL '5 minutes';
```

5. **Decrease connection timeout**:
```properties
spring.datasource.hikari.connection-timeout=10000  # 10 seconds
```

6. **Enable connection leak detection**:
```properties
spring.datasource.hikari.leak-detection-threshold=60000  # 60 seconds
```

---

## LLM Provider Issues

### 17. OpenAI Rate Limit Exceeded

**Symptom**: Chat fails with 429 error from OpenAI

```
com.openai.OpenAIException: Rate limit exceeded. Please retry after 20 seconds.
```

**Causes**:
- Too many concurrent LLM calls
- Exceeded OpenAI tier limits (Free: 3 RPM, Tier 1: 60 RPM)
- Burst traffic

**Resolution**:

1. **Check current rate limit**:
```bash
# OpenAI returns rate limit headers
curl -i https://api.openai.com/v1/chat/completions \
  -H "Authorization: Bearer $OPENAI_API_KEY" \
  -H "Content-Type: application/json" \
  -d '{"model": "gpt-4", "messages": [{"role": "user", "content": "test"}]}'

# Look for headers:
# x-ratelimit-limit-requests: 10000
# x-ratelimit-remaining-requests: 9999
```

2. **Implement exponential backoff** (already in code):
```java
@Retryable(
  value = {OpenAIRateLimitException.class},
  maxAttempts = 3,
  backoff = @Backoff(delay = 1000, multiplier = 2)
)
```

3. **Increase cache hit rate** (reduces API calls):
```promql
# Monitor cache effectiveness
sum(rate(llm_cache_hits_total[5m])) / 
sum(rate(llm_calls_total[5m]))
# Target: >50%
```

4. **Upgrade OpenAI tier**:
   - Visit https://platform.openai.com/account/limits
   - Tier 1: $5 spent → 60 RPM
   - Tier 2: $50 spent → 5000 RPM

5. **Use fallback provider** (Claude, Gemini):
```properties
# Primary: OpenAI, Fallback: Claude
llm.openai.enabled=true
llm.anthropic.enabled=true
```

6. **Rate limit application requests**:
```properties
# Limit chat to 5 requests per 15 minutes (already configured)
rate-limit.chat.requests-per-minute=5
rate-limit.chat.window-minutes=15
```

---

## Related Documentation

- [Getting Started](./getting-started/local-setup.md) — Setup instructions
- [Configuration Reference](./configuration/reference.md) — All configuration options
- [Monitoring](./monitoring/overview.md) — Grafana dashboards and metrics
- [API Reference](./api/reference.md) — API error codes and responses
- [Architecture](./architecture/overview.md) — System architecture

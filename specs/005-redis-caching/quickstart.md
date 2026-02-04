# Quickstart: Redis Caching Layer

**Feature**: 005-redis-caching
**Date**: 2026-02-04

## Prerequisites

- Java 25+
- Docker and Docker Compose
- Redis CLI (optional, for debugging)

## Local Development Setup

### 1. Start Redis with Docker Compose

The updated `docker-compose.yml` includes a Redis service:

```bash
# Start all services including Redis
docker-compose up -d

# Verify Redis is running
docker-compose ps
# Should show: legal-ai-redis ... Up

# Test Redis connection
docker exec legal-ai-redis redis-cli ping
# Should return: PONG
```

### 2. Environment Variables

Add to your `.env` file or export:

```bash
# Redis Configuration
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=            # Empty for local dev
REDIS_DATABASE=0
REDIS_TIMEOUT=2000
REDIS_MAX_CONNECTIONS=10
```

### 3. Run the Application

```bash
# Option 1: Maven
./mvnw spring-boot:run

# Option 2: Docker Compose (full stack)
docker-compose up -d app
```

### 4. Verify Cache is Working

```bash
# 1. Make a chat request
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message": "What is a liability clause?", "sessionId": "test-session"}'

# 2. Check Redis for cached entry
docker exec legal-ai-redis redis-cli KEYS "legal-ai:chat:*"
# Should show the cache key

# 3. Repeat the same request - should be faster (cache hit)
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message": "What is a liability clause?", "sessionId": "test-session"}'
```

## Kubernetes Deployment

### 1. Create Secrets

```bash
# Create Redis secrets
kubectl create secret generic redis-secrets \
  --namespace=legal-ai \
  --from-literal=redis-password=your-secure-password

# Or use the provided script
./k8s/scripts/create-secrets.sh
```

### 2. Deploy to Local Cluster (minikube/kind)

```bash
# Deploy with local overlay (includes Redis)
kubectl apply -k k8s/overlays/local

# Verify Redis pod is running
kubectl get pods -n legal-ai -l app=redis
# Should show: redis-0 ... Running

# Check Redis service
kubectl get svc -n legal-ai redis
```

### 3. Deploy to Production

For production, use a managed Redis service:

```bash
# Update production secrets with managed Redis connection
kubectl create secret generic redis-secrets \
  --namespace=legal-ai \
  --from-literal=redis-host=your-redis.cache.amazonaws.com \
  --from-literal=redis-port=6379 \
  --from-literal=redis-password=your-password \
  --from-literal=redis-ssl-enabled=true

# Deploy without StatefulSet Redis (uses external service)
kubectl apply -k k8s/overlays/production
```

## Validation Checklist

### US1: Fast Repeated Query Responses

- [ ] First query takes 2-5 seconds (LLM processing)
- [ ] Same query returns in <100ms (cache hit)
- [ ] Redis shows cache entry: `KEYS "legal-ai:chat:*"`

### US2: Session State Persistence

- [ ] Login and note session cookie
- [ ] Restart application: `docker-compose restart app`
- [ ] Session remains valid (no re-login required)
- [ ] Redis shows session: `KEYS "legal-ai:session:*"`

### US3: LLM Response Caching

- [ ] Common query cached globally: `KEYS "legal-ai:query:*"`
- [ ] Multiple users get same cached response
- [ ] Check cache hit count increases

### US4: Analysis Results Caching

- [ ] Run contract analysis
- [ ] Verify cache entry: `KEYS "legal-ai:analysis:*"`
- [ ] Re-request analysis - returns instantly
- [ ] Delete document - cache invalidated

### US5: Cache Observability

- [ ] Health endpoint shows Redis status:
  ```bash
  curl http://localhost:8080/actuator/health
  # Should include: "redis": { "status": "UP" }
  ```
- [ ] Cache metrics available:
  ```bash
  curl http://localhost:8080/actuator/metrics/cache.gets
  curl http://localhost:8080/actuator/metrics/cache.puts
  ```

## Testing Redis Failover

### Simulate Redis Outage

```bash
# Stop Redis
docker-compose stop redis

# Make a request - should still work (graceful degradation)
curl -X POST http://localhost:8080/api/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"message": "What is a contract?", "sessionId": "test"}'

# Check logs for fallback message
docker-compose logs app | grep -i "redis unavailable"

# Restart Redis
docker-compose start redis

# Verify cache resumes
docker exec legal-ai-redis redis-cli KEYS "*"
```

## Redis CLI Commands

```bash
# Connect to Redis
docker exec -it legal-ai-redis redis-cli

# Useful commands:
KEYS "legal-ai:*"           # List all cache keys
GET "legal-ai:chat:..."     # Get specific cache entry
TTL "legal-ai:chat:..."     # Check TTL remaining
INFO memory                  # Memory usage stats
INFO stats                   # Hit/miss statistics
DBSIZE                       # Total keys count

# Clear specific namespace
KEYS "legal-ai:chat:*" | xargs redis-cli DEL

# Clear all (DANGER - dev only)
FLUSHDB
```

## Troubleshooting

### Redis Connection Refused

```bash
# Check if Redis is running
docker-compose ps redis

# Check Redis logs
docker-compose logs redis

# Verify network connectivity
docker exec legal-ai-app ping redis
```

### Cache Not Working

```bash
# Verify Spring Cache is enabled
grep -r "@EnableCaching" src/main/java/

# Check application logs for cache operations
docker-compose logs app | grep -i cache

# Verify Redis is receiving commands
docker exec legal-ai-redis redis-cli MONITOR
```

### Session Not Persisting

```bash
# Verify Spring Session Redis is active
docker-compose logs app | grep -i "session"

# Check session keys in Redis
docker exec legal-ai-redis redis-cli KEYS "*session*"

# Verify session namespace
docker exec legal-ai-redis redis-cli KEYS "legal-ai:session:*"
```

### High Memory Usage

```bash
# Check Redis memory
docker exec legal-ai-redis redis-cli INFO memory

# List largest keys
docker exec legal-ai-redis redis-cli --bigkeys

# Check eviction stats
docker exec legal-ai-redis redis-cli INFO stats | grep evicted
```

## Performance Monitoring

### Key Metrics to Track

1. **Cache Hit Rate**: `cache.gets{result=hit}` / total gets
2. **Cache Miss Rate**: `cache.gets{result=miss}` / total gets
3. **Redis Memory Usage**: `redis_memory_used_bytes`
4. **Redis Connection Count**: `redis_connected_clients`
5. **Eviction Count**: `redis_evicted_keys_total`

### Expected Benchmarks

| Metric | Development | Production |
|--------|-------------|------------|
| Cache Hit Rate | >50% | >70% |
| Cache Response Time | <10ms | <5ms |
| Memory Usage | <500MB | <4GB |
| Connection Pool | 5-10 | 20-50 |

## Next Steps

After validation:
1. Run `/speckit.tasks` to generate implementation tasks
2. Implement caching layer following task order
3. Add comprehensive unit and integration tests
4. Update monitoring dashboards for cache metrics

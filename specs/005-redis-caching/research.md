# Research: Redis Caching Layer

**Feature**: 005-redis-caching
**Date**: 2026-02-04

## Research Tasks

### 1. Redis Client Choice

**Decision**: Lettuce (default Spring Boot client)

**Rationale**:
- Lettuce is the default Redis client in Spring Boot 3.x
- Non-blocking, reactive support (aligns with existing Reactor usage in chat streaming)
- Built-in connection pooling and cluster support
- Thread-safe for sharing across application

**Alternatives Considered**:
| Alternative | Pros | Cons | Why Rejected |
|------------|------|------|--------------|
| Jedis | Simpler API, familiar | Blocking I/O, requires connection pooling management | Not default in Spring Boot 3.x, less suitable for reactive patterns |
| Redisson | Rich features (distributed locks, collections) | Heavier dependency, more complex configuration | Overkill for caching use case |

### 2. Spring Caching Strategy

**Decision**: Spring Cache Abstraction with `@Cacheable`, `@CacheEvict`, `@CachePut`

**Rationale**:
- Declarative caching minimizes code changes
- Works transparently with existing service methods
- Supports multiple cache managers and conditional caching
- Easy to add fallback behavior

**Implementation Pattern**:
```java
@Cacheable(value = "analysisResults", key = "#documentId + ':' + #analysisType")
public AnalysisResult getAnalysis(String documentId, String analysisType) { ... }

@CacheEvict(value = "analysisResults", key = "#documentId + ':*'")
public void invalidateDocumentCache(String documentId) { ... }
```

### 3. Session Management Strategy

**Decision**: Spring Session with Redis

**Rationale**:
- Transparent session storage without code changes
- Automatic serialization/deserialization of session attributes
- Supports session expiration and cleanup
- Essential for multi-instance deployment behind load balancer

**Configuration Approach**:
- Add `spring-session-data-redis` dependency
- Configure session store type in application.properties
- Set session namespace prefix for environment isolation

### 4. Cache Key Naming Strategy

**Decision**: Hierarchical namespace pattern `{app}:{env}:{type}:{entity}:{id}:{hash}`

**Rationale**:
- Prevents key collisions across environments
- Enables selective cache invalidation by prefix
- Human-readable for debugging
- Supports pattern-based operations (KEYS, SCAN)

**Key Structure**:
```
legal-ai:prod:session:{sessionId}           # Session data
legal-ai:prod:chat:{userId}:{sessionId}:{messageHash}  # Chat responses
legal-ai:prod:analysis:{documentId}         # Analysis results
legal-ai:prod:embedding:{documentId}        # Vector embeddings
legal-ai:prod:query:{queryHash}             # Common legal queries
```

### 5. TTL Strategy by Data Type

**Decision**: Differentiated TTL based on data volatility and value

| Cache Type | TTL | Rationale |
|------------|-----|-----------|
| Session State | 30 minutes | Matches existing session timeout |
| Chat Responses | 24 hours | Balance between freshness and API cost savings |
| Analysis Results | 7 days | Expensive to compute, rarely changes |
| Vector Embeddings | 30 days | Very expensive, content-based (no change unless doc changes) |
| Common Queries | 24 hours | Legal definitions are stable |

### 6. Graceful Degradation Strategy

**Decision**: Circuit breaker pattern with fallback to direct database access

**Rationale**:
- System must remain functional when Redis is unavailable
- Users should not see errors for cache-related failures
- Operations should be logged for monitoring

**Implementation Pattern**:
```java
public AnalysisResult getAnalysis(String documentId) {
    try {
        return cacheService.get(cacheKey);
    } catch (RedisConnectionException e) {
        log.warn("Redis unavailable, falling back to database");
        return analysisService.computeAnalysis(documentId);
    }
}
```

### 7. Cache Stampede Prevention

**Decision**: Distributed locking with Redisson/Lettuce for expensive operations

**Rationale**:
- Prevents multiple instances from simultaneously computing the same expensive result
- LLM API calls are slow and costly - avoid redundant calls
- Lock with short TTL to prevent deadlocks

**Implementation**:
- Use Redis SETNX for simple distributed lock
- Lock key: `lock:{cacheKey}`
- Lock TTL: 30 seconds (max expected computation time)
- If lock not acquired, poll for cached result

### 8. Serialization Strategy

**Decision**: JSON serialization with Jackson for all cache values

**Rationale**:
- Human-readable for debugging
- Compatible with existing DTOs and records
- Spring Boot's default serializer for Redis
- Acceptable performance for caching use case

**Alternatives Considered**:
| Alternative | Pros | Cons | Why Rejected |
|------------|------|------|--------------|
| Java Serialization | Simple | Not human-readable, version fragility | Debugging difficulty, serialization issues |
| Protobuf | Compact, fast | Requires schema definition, more complex | Overkill for this use case |
| Kryo | Fast, compact | Complex configuration, less Spring support | Added complexity without clear benefit |

### 9. Redis Deployment Strategy

**Decision**: Single instance for dev/staging, Redis Sentinel or managed service for production

**Development**:
- Docker Compose service: `redis:7-alpine`
- Port: 6379 (standard)
- No persistence (in-memory only)

**Production**:
- Managed service preferred (AWS ElastiCache, Azure Cache for Redis)
- Alternative: Redis Sentinel for HA
- Memory: 8GB+ with maxmemory-policy allkeys-lru

### 10. Infrastructure Configuration

**Environment Variables**:
```
REDIS_HOST=localhost          # Redis server hostname
REDIS_PORT=6379               # Redis server port
REDIS_PASSWORD=               # Optional: Redis password
REDIS_DATABASE=0              # Redis database index (0-15)
REDIS_TIMEOUT=2000            # Connection timeout in ms
REDIS_MAX_CONNECTIONS=10      # Maximum connection pool size
REDIS_SSL_ENABLED=false       # Enable SSL/TLS (production)
```

**Spring Properties**:
```properties
# Redis Connection
spring.data.redis.host=${REDIS_HOST:localhost}
spring.data.redis.port=${REDIS_PORT:6379}
spring.data.redis.password=${REDIS_PASSWORD:}
spring.data.redis.database=${REDIS_DATABASE:0}
spring.data.redis.timeout=${REDIS_TIMEOUT:2000}ms
spring.data.redis.lettuce.pool.max-active=${REDIS_MAX_CONNECTIONS:10}
spring.data.redis.ssl.enabled=${REDIS_SSL_ENABLED:false}

# Spring Session
spring.session.store-type=redis
spring.session.redis.namespace=legal-ai:session

# Cache Configuration
spring.cache.type=redis
spring.cache.redis.time-to-live=86400000  # 24h default TTL
spring.cache.redis.key-prefix=legal-ai:cache:
spring.cache.redis.use-key-prefix=true
```

## Technology Stack Summary

| Component | Technology | Version |
|-----------|------------|---------|
| Redis Server | Redis | 7.x |
| Java Client | Lettuce | (Spring Boot managed) |
| Session Store | Spring Session Redis | (Spring Boot managed) |
| Cache Abstraction | Spring Cache | (Spring Boot managed) |
| Serialization | Jackson JSON | (Spring Boot managed) |
| Testing | Testcontainers Redis | (latest) |

## Risk Assessment

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Redis unavailability | Medium | High | Graceful degradation to database |
| Cache stampede | Low | Medium | Distributed locking |
| Memory exhaustion | Low | Medium | LRU eviction policy, memory limits |
| Stale cache data | Medium | Low | TTL strategy, cache invalidation on updates |
| Serialization errors | Low | Low | Consistent Jackson configuration |

## Open Questions (Resolved)

1. **Q**: Should we use Redis Cluster or Sentinel for production?
   **A**: Start with managed service (ElastiCache/Azure Cache) - simpler operations, built-in HA

2. **Q**: How to handle cache warm-up after Redis restart?
   **A**: No pre-warming - cache builds organically from traffic (per spec assumptions)

3. **Q**: Should embeddings be cached in Redis or only in pgvector?
   **A**: Cache in Redis for fast retrieval, pgvector remains source of truth for similarity search

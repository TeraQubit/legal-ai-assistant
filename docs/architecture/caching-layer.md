# Caching Layer Architecture

**Redis-based distributed caching** — Multi-layer caching strategy for LLM responses, embeddings, and session data.

---

## Cache Architecture Overview

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Cache as Redis Cache
    participant LLM as OpenAI/Claude
    participant DB as PostgreSQL
    
    Client->>Controller: POST /api/chat
    Controller->>Service: processMessage(query, session)
    
    Service->>Cache: Check cache key = hash(query + context)
    
    alt Cache Hit
        Cache-->>Service: Return cached response
        Service-->>Controller: Stream cached response
        Controller-->>Client: SSE stream (200-500ms)
    else Cache Miss
        Service->>LLM: Generate response
        LLM-->>Service: Response (2-5s)
        Service->>Cache: Store response (TTL 24h)
        Service->>DB: Save to chat_history
        Service-->>Controller: Stream fresh response
        Controller-->>Client: SSE stream (2-5s)
    end
```

---

## Cache Namespaces

The system uses **multiple cache namespaces** for different data types.

| Service | Namespace Prefix | TTL | Key Pattern | Purpose |
|---------|------------------|-----|-------------|---------|
| `CachedChatService` | `chat:` | 24 hours | `chat:session:{id}:query:{hash}` | Chat responses |
| `CachedAgentService` | `agent:` | 24 hours | `agent:{type}:query:{hash}` | Agent responses |
| `CachedAnalysisService` | `analysis:` | 7 days | `analysis:doc:{id}:type:{type}` | Document analysis |
| `CachedDocumentService` | `document:` | 30 days | `document:session:{id}:file:{name}` | Document metadata |
| `EmbeddingService` | `embedding:` | 30 days | `embedding:text:{hash}` | Vector embeddings |
| `SessionService` | `session:` | 1 hour | `session:user:{id}` | Session data |

---

## Caching Strategies

### 1. Cache-Aside Pattern (CachedChatService)

**Pattern**: Application manages cache explicitly (check → miss → load → populate)

```java
@Service
public class CachedChatService {
    private final ChatService chatService;
    private final RedisTemplate<String, String> redisTemplate;
    
    @Value("${cache.chat.ttl:86400}")  // 24 hours
    private long ttl;
    
    public Flux<String> chat(String userMessage, Long sessionId) {
        // 1. Generate cache key
        String cacheKey = generateCacheKey(userMessage, sessionId);
        
        // 2. Check cache
        String cachedResponse = redisTemplate.opsForValue().get(cacheKey);
        
        if (cachedResponse != null) {
            // Cache hit: Return immediately
            return Flux.just(cachedResponse);
        }
        
        // 3. Cache miss: Execute LLM call
        return chatService.chat(userMessage, sessionId)
            .collectList()
            .flatMapMany(chunks -> {
                String fullResponse = String.join("", chunks);
                
                // 4. Store in cache
                redisTemplate.opsForValue().set(
                    cacheKey, 
                    fullResponse, 
                    Duration.ofSeconds(ttl)
                );
                
                return Flux.fromIterable(chunks);
            });
    }
    
    private String generateCacheKey(String userMessage, Long sessionId) {
        // Include session context in key to avoid cross-session leakage
        String contextHash = getContextHash(sessionId);  // Hashes session docs
        String queryHash = DigestUtils.md5DigestAsHex(userMessage.getBytes());
        
        return String.format("chat:session:%d:query:%s:context:%s", 
            sessionId, queryHash, contextHash);
    }
}
```

**Key Generation Logic**:
- **User query hash**: MD5 of query text
- **Context hash**: Hash of session documents (invalidates when docs change)
- **Session ID**: Prevents cross-session cache pollution

**Why Cache-Aside?**
- Full control over when to cache
- Easy to invalidate specific entries
- Handles streaming responses gracefully

---

### 2. Spring Cache Abstraction (@Cacheable)

**Pattern**: Declarative caching via annotations

```java
@Service
public class CachedAnalysisService {
    
    @Cacheable(
        value = "analysis",
        key = "#documentId + ':' + #analysisType",
        unless = "#result == null"
    )
    public AnalysisResult analyzeDocument(Long documentId, String analysisType) {
        // Expensive analysis operation
        return documentAnalysisService.analyze(documentId, analysisType);
    }
    
    @CacheEvict(value = "analysis", key = "#documentId + ':*'")
    public void invalidateDocumentAnalysis(Long documentId) {
        // Evict all analysis caches for this document
    }
}
```

**Configuration** (CacheConfig.java):
```java
@Configuration
@EnableCaching
public class CacheConfig {
    
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofDays(7))  // Default TTL
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    new StringRedisSerializer()
                )
            )
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    new GenericJackson2JsonRedisSerializer()
                )
            );
        
        // Per-cache TTL overrides
        Map<String, RedisCacheConfiguration> cacheConfigs = Map.of(
            "chat", defaultConfig.entryTtl(Duration.ofHours(24)),
            "agent", defaultConfig.entryTtl(Duration.ofHours(24)),
            "analysis", defaultConfig.entryTtl(Duration.ofDays(7)),
            "document", defaultConfig.entryTtl(Duration.ofDays(30)),
            "embedding", defaultConfig.entryTtl(Duration.ofDays(30)),
            "session", defaultConfig.entryTtl(Duration.ofHours(1))
        );
        
        return RedisCacheManager.builder(factory)
            .cacheDefaults(defaultConfig)
            .withInitialCacheConfigurations(cacheConfigs)
            .build();
    }
}
```

---

### 3. Distributed Locking (DistributedLockService)

**Use Case**: Prevent cache stampede (multiple requests generating same expensive result)

```java
@Service
public class DistributedLockService {
    private final RedisTemplate<String, String> redisTemplate;
    
    public <T> T executeWithLock(String lockKey, 
                                  Duration timeout, 
                                  Supplier<T> operation) {
        String lockValue = UUID.randomUUID().toString();
        
        try {
            // 1. Acquire lock
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                "lock:" + lockKey, 
                lockValue, 
                timeout
            );
            
            if (Boolean.FALSE.equals(acquired)) {
                // Lock held by another process, wait
                return waitForResult(lockKey, timeout);
            }
            
            // 2. Execute operation
            T result = operation.get();
            
            // 3. Store result for waiters
            redisTemplate.opsForValue().set(
                "result:" + lockKey, 
                serialize(result), 
                timeout
            );
            
            return result;
            
        } finally {
            // 4. Release lock (only if we still hold it)
            releaseLock("lock:" + lockKey, lockValue);
        }
    }
    
    private void releaseLock(String lockKey, String lockValue) {
        // Lua script for atomic check-and-delete
        String script = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end
            """;
        
        redisTemplate.execute(
            RedisScript.of(script, Long.class),
            List.of(lockKey),
            lockValue
        );
    }
}
```

**Usage Example**:
```java
public String expensiveOperation(String query) {
    String lockKey = "expensive:" + DigestUtils.md5DigestAsHex(query.getBytes());
    
    return lockService.executeWithLock(
        lockKey,
        Duration.ofSeconds(30),
        () -> chatService.generateResponse(query)  // Only one request executes
    );
}
```

**Cache Stampede Prevention**:
1. First request acquires lock → generates response → stores in cache
2. Concurrent requests wait → read result from "result:" key
3. Result available to all within timeout window

---

## Cache Invalidation Strategy

### Document Upload Invalidation

```java
@Service
public class DocumentService {
    private final CacheManager cacheManager;
    
    public DocumentMetadata uploadDocument(MultipartFile file, Long sessionId) {
        // 1. Process document
        DocumentMetadata metadata = processDocument(file, sessionId);
        
        // 2. Invalidate session chat cache (context changed)
        Cache chatCache = cacheManager.getCache("chat");
        if (chatCache != null) {
            chatCache.evict("session:" + sessionId);  // Wildcard eviction
        }
        
        // 3. Invalidate document cache
        Cache docCache = cacheManager.getCache("document");
        if (docCache != null) {
            docCache.evict("session:" + sessionId);
        }
        
        return metadata;
    }
}
```

### Session Expiration Invalidation

```java
@Scheduled(fixedRate = 300000)  // Every 5 minutes
public void cleanupExpiredSessions() {
    List<Long> expiredSessionIds = sessionRepository.findExpiredSessions();
    
    for (Long sessionId : expiredSessionIds) {
        // Evict all cache keys associated with session
        cacheManager.getCacheNames().forEach(cacheName -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.evict("session:" + sessionId);
            }
        });
    }
}
```

### Manual Cache Clear (Admin Endpoint)

```java
@RestController
@RequestMapping("/admin/cache")
public class CacheAdminController {
    
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{cacheName}")
    public ResponseEntity<Void> clearCache(@PathVariable String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}
```

---

## Cache Metrics

### Built-in Spring Cache Metrics

```java
@Configuration
public class CacheMetricsConfig {
    
    @Bean
    public CacheMetricsRegistrar cacheMetricsRegistrar(
            CacheManager cacheManager, 
            MeterRegistry meterRegistry) {
        
        return new CacheMetricsRegistrar(cacheManager, meterRegistry);
    }
}
```

**Available Metrics**:
| Metric | Type | Labels | Purpose |
|--------|------|--------|---------|
| `cache.gets` | Counter | `cache`, `result=[hit|miss]` | Hit/miss rate |
| `cache.puts` | Counter | `cache` | Cache write operations |
| `cache.evictions` | Counter | `cache` | Eviction count |
| `cache.size` | Gauge | `cache` | Current cache size |

**Prometheus Queries**:
```promql
# Cache hit rate
rate(cache_gets_total{result="hit"}[5m]) 
/ 
rate(cache_gets_total[5m])

# Cache miss rate
rate(cache_gets_total{result="miss"}[5m]) 
/ 
rate(cache_gets_total[5m])

# Cache size by namespace
cache_size{cache=~"chat|agent|analysis"}
```

---

## Redis Configuration

### application.yml

```yaml
spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      timeout: 2000ms
      
      lettuce:
        pool:
          max-active: 20      # Max connections
          max-idle: 10        # Max idle connections
          min-idle: 5         # Min idle connections
          max-wait: 2000ms    # Max wait for connection
      
      # Redis Sentinel (HA setup)
      sentinel:
        master: mymaster
        nodes:
          - redis-sentinel-1:26379
          - redis-sentinel-2:26379
          - redis-sentinel-3:26379

  cache:
    type: redis
    redis:
      time-to-live: 86400000  # 24 hours (default)
      cache-null-values: false
      use-key-prefix: true
      key-prefix: "legal-ai:"
```

### Redis Persistence Configuration

```bash
# redis.conf
save 900 1      # Save if 1 key changed in 900s
save 300 10     # Save if 10 keys changed in 300s
save 60 10000   # Save if 10000 keys changed in 60s

appendonly yes  # Enable AOF (Append-Only File)
appendfsync everysec  # Fsync every second (balance durability/performance)

maxmemory 2gb   # Max memory usage
maxmemory-policy allkeys-lru  # Evict LRU keys when full
```

---

## Performance Characteristics

### Cache Performance

| Operation | Latency | Notes |
|-----------|---------|-------|
| Cache hit | 1-5ms | Redis GET operation |
| Cache miss + LLM | 2-5s | OpenAI/Claude API latency |
| Cache write | 2-10ms | Redis SET with TTL |
| Lock acquisition | 5-15ms | SET NX + GET check |

### Memory Usage

**Estimation** (per cache entry):
- **Chat response**: ~1-2 KB (500-1000 tokens)
- **Agent response**: ~2-4 KB (1000-2000 tokens)
- **Embedding**: 6 KB (1536 floats × 4 bytes)
- **Document metadata**: ~500 bytes

**Total for 10,000 users** (assuming 50 chat messages/user/day):
- 500,000 chat entries × 2 KB = **1 GB**
- 50,000 embeddings × 6 KB = **300 MB**
- Total: **~1.5 GB** (plus overhead)

**Redis Memory Requirement**: 2-4 GB recommended

---

## Cache Warming Strategies

### Pre-populate Common Queries

```java
@Component
public class CacheWarmupService {
    
    @EventListener(ApplicationReadyEvent.class)
    public void warmupCache() {
        List<String> commonQueries = List.of(
            "What is a non-compete agreement?",
            "Explain force majeure clauses",
            "What are liquidated damages?"
        );
        
        for (String query : commonQueries) {
            // Pre-generate responses
            chatService.chat(query, null).blockLast();
        }
    }
}
```

### Predictive Caching (Advanced)

```java
public void predictiveCache(String userMessage, Long sessionId) {
    // Analyze query patterns
    List<String> relatedQueries = queryAnalyzer.findRelatedQueries(userMessage);
    
    // Pre-fetch likely follow-up queries
    relatedQueries.forEach(query -> 
        CompletableFuture.runAsync(() -> 
            chatService.chat(query, sessionId).blockLast()
        )
    );
}
```

---

## Troubleshooting

### Issue: High cache miss rate (> 50%)

**Diagnosis**:
```bash
# Check hit/miss ratio
redis-cli
> INFO stats
# Look for: keyspace_hits, keyspace_misses
```

**Possible Causes**:
1. **Cache keys too specific** (include unnecessary session details)
2. **TTL too short** (entries expire before reuse)
3. **High query variability** (users ask unique questions)

**Solutions**:
- Normalize query keys (remove punctuation, lowercase)
- Increase TTL: `cache.chat.ttl=172800` (48 hours)
- Implement query similarity matching (fuzzy cache lookup)

### Issue: Redis memory limit reached

**Symptoms**:
```
OOM command not allowed when used memory > 'maxmemory'
```

**Solutions**:
1. **Increase maxmemory**:
   ```conf
   maxmemory 4gb
   ```

2. **Enable eviction policy**:
   ```conf
   maxmemory-policy allkeys-lru  # Evict least recently used
   ```

3. **Reduce TTLs**:
   ```yaml
   cache:
     chat:
       ttl: 43200  # 12 hours instead of 24
   ```

4. **Clear stale caches**:
   ```bash
   redis-cli FLUSHDB  # Clear current database
   ```

### Issue: Cache stampede on popular queries

**Symptom**: Multiple LLM calls for same query at once

**Solution**: Use distributed locking (see [Distributed Locking](#3-distributed-locking-distributedlockservice))

### Issue: Stale cache after document upload

**Symptom**: Old responses returned after new documents added

**Solution**: Invalidate session cache on document upload
```java
cacheManager.getCache("chat").evict("session:" + sessionId);
```

---

## Related Documentation

- [System Overview](./overview.md) — Cache layer in overall architecture
- [Multi-Agent System](./multi-agent-system.md) — Agent response caching
- [RAG Pipeline](./rag-pipeline.md) — Embedding caching strategies
- [Monitoring > Custom Metrics](../monitoring/custom-metrics.md) — Cache performance metrics
- [Configuration Reference](../configuration/reference.md) — Cache configuration options

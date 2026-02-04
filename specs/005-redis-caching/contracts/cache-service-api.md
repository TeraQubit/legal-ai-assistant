# Cache Service Internal API

**Feature**: 005-redis-caching
**Date**: 2026-02-04

This document defines the internal service interfaces for the caching layer. These are not REST APIs but Java service contracts.

## RedisCacheService Interface

```java
/**
 * Core cache operations with Redis.
 * Provides abstraction over Spring Cache with fallback handling.
 */
public interface RedisCacheService {

    /**
     * Get value from cache.
     * @param cacheName The cache namespace
     * @param key The cache key
     * @return Optional containing cached value if present
     */
    <T> Optional<T> get(String cacheName, String key, Class<T> type);

    /**
     * Put value into cache with default TTL.
     * @param cacheName The cache namespace
     * @param key The cache key
     * @param value The value to cache
     */
    <T> void put(String cacheName, String key, T value);

    /**
     * Put value into cache with custom TTL.
     * @param cacheName The cache namespace
     * @param key The cache key
     * @param value The value to cache
     * @param ttl Time-to-live duration
     */
    <T> void put(String cacheName, String key, T value, Duration ttl);

    /**
     * Evict single cache entry.
     * @param cacheName The cache namespace
     * @param key The cache key
     */
    void evict(String cacheName, String key);

    /**
     * Evict all entries matching pattern.
     * @param pattern Key pattern (e.g., "analysis:doc123:*")
     */
    void evictByPattern(String pattern);

    /**
     * Clear entire cache namespace.
     * @param cacheName The cache namespace to clear
     */
    void clearNamespace(String cacheName);

    /**
     * Check if Redis is available.
     * @return true if Redis is connected and responsive
     */
    boolean isAvailable();
}
```

## CacheKeyGenerator Interface

```java
/**
 * Generates consistent cache keys.
 */
public interface CacheKeyGenerator {

    /**
     * Generate chat response cache key.
     */
    String chatKey(UUID userId, String sessionId, String messageHash);

    /**
     * Generate analysis result cache key.
     */
    String analysisKey(String documentId, String analysisType);

    /**
     * Generate embedding cache key.
     */
    String embeddingKey(String documentId, int chunkIndex);

    /**
     * Generate common query cache key.
     */
    String queryKey(String queryHash);

    /**
     * Generate document metadata cache key.
     */
    String documentKey(String documentId);

    /**
     * Generate distributed lock key.
     */
    String lockKey(String resourceType, String resourceId);
}
```

## CacheMetricsService Interface

```java
/**
 * Cache statistics and health reporting.
 */
public interface CacheMetricsService {

    /**
     * Get cache statistics for a namespace.
     */
    CacheStatistics getStatistics(String cacheName);

    /**
     * Get overall cache health.
     */
    CacheHealth getHealth();

    /**
     * Record cache hit.
     */
    void recordHit(String cacheName);

    /**
     * Record cache miss.
     */
    void recordMiss(String cacheName);
}

/**
 * Cache statistics DTO.
 */
public record CacheStatistics(
    String cacheName,
    long hits,
    long misses,
    double hitRate,
    long size,
    long evictions
) {}

/**
 * Cache health DTO.
 */
public record CacheHealth(
    boolean available,
    long usedMemoryBytes,
    long maxMemoryBytes,
    double memoryUsagePercent,
    int connectedClients,
    String version
) {}
```

## DistributedLockService Interface

```java
/**
 * Distributed locking for cache stampede prevention.
 */
public interface DistributedLockService {

    /**
     * Try to acquire a lock.
     * @param lockKey The lock key
     * @param ttl Lock timeout duration
     * @return Lock token if acquired, empty if not
     */
    Optional<String> tryLock(String lockKey, Duration ttl);

    /**
     * Release a previously acquired lock.
     * @param lockKey The lock key
     * @param lockToken The token returned from tryLock
     */
    void unlock(String lockKey, String lockToken);

    /**
     * Execute with lock, waiting if necessary.
     * @param lockKey The lock key
     * @param ttl Lock timeout
     * @param waitTimeout Max time to wait for lock
     * @param action The action to execute while holding lock
     * @return Result of action
     */
    <T> T executeWithLock(String lockKey, Duration ttl, Duration waitTimeout, Supplier<T> action);
}
```

## Cache Configuration DTOs

```java
/**
 * Cache configuration for a specific namespace.
 */
public record CacheConfig(
    String name,
    Duration defaultTtl,
    long maxSize,
    boolean enableStatistics
) {}

/**
 * Default cache configurations.
 */
public class CacheDefaults {
    public static final CacheConfig SESSION = new CacheConfig(
        "session", Duration.ofMinutes(30), 10000, true);
    public static final CacheConfig CHAT = new CacheConfig(
        "chat", Duration.ofHours(24), 100000, true);
    public static final CacheConfig ANALYSIS = new CacheConfig(
        "analysis", Duration.ofDays(7), 10000, true);
    public static final CacheConfig EMBEDDING = new CacheConfig(
        "embedding", Duration.ofDays(30), 500000, false);
    public static final CacheConfig QUERY = new CacheConfig(
        "query", Duration.ofHours(24), 50000, true);
    public static final CacheConfig DOCUMENT = new CacheConfig(
        "document", Duration.ofDays(7), 50000, true);
}
```

## Usage Examples

### Caching Chat Responses

```java
@Service
public class CachedChatService {
    private final RedisCacheService cache;
    private final CacheKeyGenerator keyGen;
    private final AiChatService chatService;

    public String getResponse(UUID userId, String sessionId, String message) {
        String hash = DigestUtils.sha256Hex(message.toLowerCase());
        String key = keyGen.chatKey(userId, sessionId, hash);

        return cache.get(CacheNames.CHAT, key, ChatCacheEntry.class)
            .map(ChatCacheEntry::response)
            .orElseGet(() -> {
                String response = chatService.chat(sessionId, userId, message);
                cache.put(CacheNames.CHAT, key, new ChatCacheEntry(
                    hash, message, response, "GENERAL", 0,
                    Instant.now(), 0
                ));
                return response;
            });
    }
}
```

### Cache Stampede Prevention

```java
@Service
public class CachedAnalysisService {
    private final RedisCacheService cache;
    private final DistributedLockService lockService;
    private final ContractAnalysisService analysisService;

    public AnalysisResult getAnalysis(String documentId) {
        String cacheKey = "analysis:" + documentId + ":FULL";

        // Try cache first
        return cache.get(CacheNames.ANALYSIS, cacheKey, AnalysisCacheEntry.class)
            .map(AnalysisCacheEntry::result)
            .orElseGet(() -> computeWithLock(documentId, cacheKey));
    }

    private AnalysisResult computeWithLock(String documentId, String cacheKey) {
        String lockKey = "lock:analysis:" + documentId;

        return lockService.executeWithLock(lockKey,
            Duration.ofSeconds(60),
            Duration.ofSeconds(120),
            () -> {
                // Double-check cache after acquiring lock
                return cache.get(CacheNames.ANALYSIS, cacheKey, AnalysisCacheEntry.class)
                    .map(AnalysisCacheEntry::result)
                    .orElseGet(() -> {
                        AnalysisResult result = analysisService.analyze(documentId);
                        cache.put(CacheNames.ANALYSIS, cacheKey,
                            new AnalysisCacheEntry(documentId, "FULL",
                                Instant.now(), result, 0));
                        return result;
                    });
            });
    }
}
```

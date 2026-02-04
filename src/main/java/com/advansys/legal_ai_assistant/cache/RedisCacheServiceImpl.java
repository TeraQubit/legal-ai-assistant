package com.advansys.legal_ai_assistant.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisCacheServiceImpl implements RedisCacheService {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheServiceImpl.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final CacheKeyGenerator cacheKeyGenerator;
    private final ObjectMapper objectMapper;
    private final Duration defaultTtl;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final int failureThreshold = 3;
    private final Duration openDuration = Duration.ofSeconds(30);
    private volatile Instant circuitOpenedAt;

    public RedisCacheServiceImpl(RedisTemplate<String, Object> redisTemplate,
                                 CacheKeyGenerator cacheKeyGenerator,
                                 ObjectMapper objectMapper,
                                 CacheConfig cacheConfig) {
        this.redisTemplate = redisTemplate;
        this.cacheKeyGenerator = cacheKeyGenerator;
        this.objectMapper = objectMapper;
        this.defaultTtl = cacheConfig.defaultTtl();
    }

    @Override
    public <T> Optional<T> get(String namespace, String key, Class<T> type) {
        String cacheKey = cacheKeyGenerator.generate(namespace, key);
        if (isCircuitOpen()) {
            log.warn("Redis circuit open. Skipping cache GET for key {}", cacheKey);
            return Optional.empty();
        }
        try {
            Object value = redisTemplate.opsForValue().get(cacheKey);
            if (value == null) {
                recordSuccess();
                log.debug("Cache miss for key {}", cacheKey);
                return Optional.empty();
            }
            if (type.isInstance(value)) {
                recordSuccess();
                log.debug("Cache hit for key {}", cacheKey);
                return Optional.of(type.cast(value));
            }
            recordSuccess();
            log.debug("Cache hit for key {}", cacheKey);
            return Optional.ofNullable(objectMapper.convertValue(value, type));
        } catch (DataAccessException ex) {
            recordFailure();
            log.warn("Redis unavailable while reading key {}. Falling back.", cacheKey, ex);
            return Optional.empty();
        }
    }

    @Override
    public void put(String namespace, String key, Object value) {
        put(namespace, key, value, defaultTtl);
    }

    @Override
    public void put(String namespace, String key, Object value, Duration ttl) {
        if (value == null) {
            return;
        }
        String cacheKey = cacheKeyGenerator.generate(namespace, key);
        if (isCircuitOpen()) {
            log.warn("Redis circuit open. Skipping cache PUT for key {}", cacheKey);
            return;
        }
        try {
            if (ttl == null || ttl.isZero() || ttl.isNegative()) {
                redisTemplate.opsForValue().set(cacheKey, value);
            } else {
                redisTemplate.opsForValue().set(cacheKey, value, ttl);
            }
            recordSuccess();
            log.debug("Cached value for key {}", cacheKey);
        } catch (DataAccessException ex) {
            recordFailure();
            log.warn("Redis unavailable while writing key {}. Skipping cache.", cacheKey, ex);
        }
    }

    @Override
    public void evict(String namespace, String key) {
        String cacheKey = cacheKeyGenerator.generate(namespace, key);
        if (isCircuitOpen()) {
            log.warn("Redis circuit open. Skipping cache EVICT for key {}", cacheKey);
            return;
        }
        try {
            redisTemplate.delete(cacheKey);
            recordSuccess();
            log.debug("Evicted cache key {}", cacheKey);
        } catch (DataAccessException ex) {
            recordFailure();
            log.warn("Redis unavailable while evicting key {}.", cacheKey, ex);
        }
    }

    @Override
    public void evictByPattern(String namespace, String pattern) {
        String keyPattern = cacheKeyGenerator.pattern(namespace, pattern);
        if (isCircuitOpen()) {
            log.warn("Redis circuit open. Skipping cache EVICT pattern {}", keyPattern);
            return;
        }
        try {
            Set<String> keys = Optional.ofNullable(redisTemplate.keys(keyPattern))
                    .orElse(Collections.emptySet());
            if (!keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            recordSuccess();
            log.debug("Evicted {} keys for pattern {}", keys.size(), keyPattern);
        } catch (DataAccessException ex) {
            recordFailure();
            log.warn("Redis unavailable while evicting keys with pattern {}.", keyPattern, ex);
        }
    }

    @Override
    public void clearNamespace(String namespace) {
        evictByPattern(namespace, "*");
    }

    private boolean isCircuitOpen() {
        if (circuitOpenedAt == null) {
            return false;
        }
        if (Instant.now().isAfter(circuitOpenedAt.plus(openDuration))) {
            circuitOpenedAt = null;
            consecutiveFailures.set(0);
            return false;
        }
        return true;
    }

    private void recordFailure() {
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= failureThreshold && circuitOpenedAt == null) {
            circuitOpenedAt = Instant.now();
            log.warn("Redis circuit opened after {} consecutive failures", failures);
        }
    }

    private void recordSuccess() {
        consecutiveFailures.set(0);
        circuitOpenedAt = null;
    }
}

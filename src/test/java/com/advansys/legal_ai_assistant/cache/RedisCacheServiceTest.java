package com.advansys.legal_ai_assistant.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisCacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    private CacheConfig cacheConfig;
    private CacheKeyGenerator cacheKeyGenerator;
    private RedisCacheServiceImpl redisCacheService;

    @BeforeEach
    void setUp() {
        cacheConfig = new CacheConfig("legal-ai", "test", Duration.ofMinutes(5));
        cacheKeyGenerator = new DefaultCacheKeyGenerator(cacheConfig);
        redisCacheService = new RedisCacheServiceImpl(
                redisTemplate,
                cacheKeyGenerator,
                new ObjectMapper(),
                cacheConfig);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void get_shouldReturnCachedValue() {
        String cacheKey = "legal-ai:test:chat:message";
        when(valueOperations.get(cacheKey)).thenReturn("cached");

        Optional<String> result = redisCacheService.get(CacheNames.CHAT, "message", String.class);

        assertThat(result).contains("cached");
    }

    @Test
    void get_shouldReturnEmptyOnRedisFailure() {
        String cacheKey = "legal-ai:test:chat:message";
        when(valueOperations.get(cacheKey)).thenThrow(new RedisConnectionFailureException("down"));

        Optional<String> result = redisCacheService.get(CacheNames.CHAT, "message", String.class);

        assertThat(result).isEmpty();
    }

    @Test
    void put_shouldWriteWithDefaultTtl() {
        String cacheKey = "legal-ai:test:chat:message";

        redisCacheService.put(CacheNames.CHAT, "message", "value");

        verify(valueOperations).set(cacheKey, "value", cacheConfig.defaultTtl());
    }

    @Test
    void evictByPattern_shouldDeleteMatchingKeys() {
        String pattern = "legal-ai:test:analysis:doc-1:*";
        Set<String> keys = Set.of("legal-ai:test:analysis:doc-1:FULL");
        when(redisTemplate.keys(pattern)).thenReturn(keys);

        redisCacheService.evictByPattern(CacheNames.ANALYSIS, "doc-1:*");

        verify(redisTemplate).delete(keys);
    }
}

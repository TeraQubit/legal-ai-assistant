package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Set;
import org.springframework.data.redis.core.RedisTemplate;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CacheMetricsServiceTest {

    @Test
    void getStatistics_shouldComputeHitAndMissRates() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Counter.builder("cache.gets").tag("result", "hit").register(registry).increment(8.0);
        Counter.builder("cache.gets").tag("result", "miss").register(registry).increment(2.0);
        Counter.builder("cache.puts").register(registry).increment(5.0);

        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        CacheKeyGenerator cacheKeyGenerator = mock(CacheKeyGenerator.class);
        CacheMetricsServiceImpl service = new CacheMetricsServiceImpl(registry, redisTemplate, cacheKeyGenerator);
        CacheStatistics stats = service.getStatistics();

        assertThat(stats.hits()).isEqualTo(8);
        assertThat(stats.misses()).isEqualTo(2);
        assertThat(stats.puts()).isEqualTo(5);
        assertThat(stats.hitRate()).isEqualTo(0.8);
        assertThat(stats.missRate()).isEqualTo(0.2);
    }

    @Test
    void shouldRegisterCacheSizeGaugesPerNamespace() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        CacheKeyGenerator cacheKeyGenerator = mock(CacheKeyGenerator.class);
        when(cacheKeyGenerator.pattern(anyString(), anyString())).thenReturn("test:pattern:*");
        when(redisTemplate.keys(anyString())).thenReturn(Set.of("k1", "k2"));

        CacheMetricsServiceImpl service = new CacheMetricsServiceImpl(registry, redisTemplate, cacheKeyGenerator);
        service.registerCacheSizeGauges();

        assertThat(registry.find("cache_size").tag("cache", CacheNames.CHAT).gauge()).isNotNull();
        assertThat(registry.find("cache_size").tag("cache", CacheNames.SESSION).gauge()).isNotNull();
    }
}

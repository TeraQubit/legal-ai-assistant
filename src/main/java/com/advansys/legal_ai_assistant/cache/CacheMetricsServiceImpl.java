package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheHealth;
import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class CacheMetricsServiceImpl implements CacheMetricsService {

    private final MeterRegistry meterRegistry;
    private final RedisTemplate<String, Object> redisTemplate;
    private final CacheKeyGenerator cacheKeyGenerator;
    private final List<String> cacheNamespaces;

    public CacheMetricsServiceImpl(MeterRegistry meterRegistry,
                                   RedisTemplate<String, Object> redisTemplate,
                                   CacheKeyGenerator cacheKeyGenerator) {
        this.meterRegistry = meterRegistry;
        this.redisTemplate = redisTemplate;
        this.cacheKeyGenerator = cacheKeyGenerator;
        this.cacheNamespaces = List.of(
            CacheNames.SESSION,
            CacheNames.CHAT,
            CacheNames.ANALYSIS,
            CacheNames.EMBEDDING,
            CacheNames.QUERY,
            CacheNames.DOCUMENT,
            CacheNames.LOCK
        );
    }

    @PostConstruct
    void registerCacheSizeGauges() {
        cacheNamespaces.forEach(this::registerCacheSizeGauge);
    }

    @Override
    public CacheStatistics getStatistics() {
        long hits = Math.round(counterValue("cache.gets", "result", "hit"));
        long misses = Math.round(counterValue("cache.gets", "result", "miss"));
        long puts = Math.round(counterValue("cache.puts", null, null));
        long total = hits + misses;
        double hitRate = total > 0 ? (double) hits / total : 0.0;
        double missRate = total > 0 ? (double) misses / total : 0.0;
        return new CacheStatistics(hits, misses, puts, hitRate, missRate);
    }

    @Override
    public CacheHealth getHealth() {
        return new CacheHealth(true, getStatistics());
    }

    private double counterValue(String name, String tagKey, String tagValue) {
        Counter counter;
        if (tagKey == null || tagValue == null) {
            counter = meterRegistry.find(name).counter();
        } else {
            counter = meterRegistry.find(name).tag(tagKey, tagValue).counter();
        }
        return counter == null ? 0.0 : counter.count();
    }

    private void registerCacheSizeGauge(String namespace) {
        Gauge.builder("cache_size", () -> getCacheSize(namespace))
            .description("Current number of entries in cache namespace")
            .tag("cache", namespace)
            .register(meterRegistry);
    }

    private double getCacheSize(String namespace) {
        try {
            String pattern = cacheKeyGenerator.pattern(namespace, "*");
            Set<String> keys = redisTemplate.keys(pattern);
            return keys == null ? 0.0 : keys.size();
        } catch (DataAccessException ex) {
            return 0.0;
        }
    }
}

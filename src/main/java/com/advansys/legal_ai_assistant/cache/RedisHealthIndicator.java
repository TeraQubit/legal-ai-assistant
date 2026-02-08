package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import java.util.Properties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

@Component("redisHealthIndicator")
public class RedisHealthIndicator implements HealthIndicator {

    private final RedisConnectionFactory connectionFactory;
    private final CacheMetricsService cacheMetricsService;

    public RedisHealthIndicator(RedisConnectionFactory connectionFactory, CacheMetricsService cacheMetricsService) {
        this.connectionFactory = connectionFactory;
        this.cacheMetricsService = cacheMetricsService;
    }

    @Override
    public Health health() {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            String pong = connection.ping();
            long dbSize = connection.dbSize();
            Properties memoryInfo = connection.info("memory");
            Properties statsInfo = connection.info("stats");
            CacheStatistics statistics = cacheMetricsService.getStatistics();
            return Health.up()
                .withDetail("ping", pong)
                .withDetail("keyCount", dbSize)
                .withDetail("redisMemoryUsedBytes", readLong(memoryInfo, "used_memory"))
                .withDetail("redisMemoryMaxBytes", readLong(memoryInfo, "maxmemory"))
                .withDetail("redisEvictedKeys", readLong(statsInfo, "evicted_keys"))
                .withDetail("cacheStats", statistics)
                .build();
        } catch (Exception ex) {
            return Health.down(ex).build();
        }
    }

    private long readLong(Properties properties, String key) {
        if (properties == null) {
            return 0L;
        }
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}

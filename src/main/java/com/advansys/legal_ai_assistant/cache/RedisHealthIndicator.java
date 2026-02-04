package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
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
            CacheStatistics statistics = cacheMetricsService.getStatistics();
            return Health.up()
                .withDetail("ping", pong)
                .withDetail("keyCount", dbSize)
                .withDetail("cacheStats", statistics)
                .build();
        } catch (Exception ex) {
            return Health.down(ex).build();
        }
    }
}

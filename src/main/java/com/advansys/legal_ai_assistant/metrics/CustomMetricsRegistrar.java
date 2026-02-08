package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.util.Properties;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

@Component
public class CustomMetricsRegistrar {

    private final RedisConnectionFactory connectionFactory;
    private final MeterRegistry meterRegistry;

    public CustomMetricsRegistrar(RedisConnectionFactory connectionFactory, MeterRegistry meterRegistry) {
        this.connectionFactory = connectionFactory;
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    void registerRedisGauges() {
        Gauge.builder("redis_memory_used_bytes", this::getUsedMemory)
            .description("Redis used memory in bytes")
            .register(meterRegistry);

        Gauge.builder("redis_memory_max_bytes", this::getMaxMemory)
            .description("Redis max memory in bytes")
            .register(meterRegistry);

        Gauge.builder("redis_connected_clients", this::getConnectedClients)
            .description("Redis connected clients")
            .register(meterRegistry);
    }

    private double getUsedMemory() {
        return readInfoLong("memory", "used_memory");
    }

    private double getMaxMemory() {
        return readInfoLong("memory", "maxmemory");
    }

    private double getConnectedClients() {
        return readInfoLong("clients", "connected_clients");
    }

    private long readInfoLong(String section, String key) {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            Properties info = connection.info(section);
            if (info == null) {
                return 0L;
            }
            String value = info.getProperty(key);
            if (value == null || value.isBlank()) {
                return 0L;
            }
            return Long.parseLong(value.trim());
        } catch (Exception ex) {
            return 0L;
        }
    }
}
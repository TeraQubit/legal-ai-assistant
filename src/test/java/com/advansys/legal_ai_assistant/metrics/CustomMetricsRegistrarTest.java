package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomMetricsRegistrarTest {

    @Test
    void shouldRegisterRedisMemoryGauges() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);

        Properties memory = new Properties();
        memory.setProperty("used_memory", "1024");
        memory.setProperty("maxmemory", "2048");
        Properties clients = new Properties();
        clients.setProperty("connected_clients", "3");

        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.info("memory")).thenReturn(memory);
        when(connection.info("clients")).thenReturn(clients);

        CustomMetricsRegistrar registrar = new CustomMetricsRegistrar(connectionFactory, registry);
        registrar.registerRedisGauges();

        assertThat(registry.find("redis_memory_used_bytes").gauge()).isNotNull();
        assertThat(registry.find("redis_memory_max_bytes").gauge()).isNotNull();
        assertThat(registry.find("redis_connected_clients").gauge()).isNotNull();
    }
}
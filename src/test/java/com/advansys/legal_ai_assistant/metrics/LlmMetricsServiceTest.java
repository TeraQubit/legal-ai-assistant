package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LlmMetricsServiceTest {

    @Test
    void shouldRecordLlmMetrics() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        LlmMetricsService service = new LlmMetricsService(registry);

        Timer.Sample sample = service.startTimer();
        service.recordCall("gpt-4o", "chat", sample, false, null);
        service.recordTokens("gpt-4o", "input", 42);
        service.recordCacheHit("chat");
        service.recordCacheMiss("chat");
        service.recordCallDuration("gpt-4o", "chat", Duration.ofMillis(150));

        assertThat(registry.find("llm_calls_total")
            .tags("model", "gpt-4o", "operation", "chat")
            .counter()).isNotNull();
        assertThat(registry.find("llm_call_duration_seconds")
            .tags("model", "gpt-4o", "operation", "chat")
            .timer().count()).isGreaterThanOrEqualTo(1);
        assertThat(registry.find("llm_tokens_total")
            .tags("model", "gpt-4o", "direction", "input")
            .counter().count()).isEqualTo(42);
        assertThat(registry.find("llm_cache_hits_total")
            .tags("operation", "chat")
            .counter().count()).isEqualTo(1);
        assertThat(registry.find("llm_cache_misses_total")
            .tags("operation", "chat")
            .counter().count()).isEqualTo(1);
    }

    @Test
    void shouldRecordLlmErrors() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        LlmMetricsService service = new LlmMetricsService(registry);

        Timer.Sample sample = service.startTimer();
        service.recordCall("gpt-4o", "analysis", sample, true, "TimeoutException");

        assertThat(registry.find("llm_errors_total")
            .tags("model", "gpt-4o", "error_type", "TimeoutException")
            .counter().count()).isEqualTo(1);
    }
}
package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class LlmMetricsService {

    private final MeterRegistry meterRegistry;

    public LlmMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    public void recordCall(String model, String operation, Timer.Sample sample, boolean error, String errorType) {
        String resolvedModel = normalize(model, "unknown");
        String resolvedOperation = normalize(operation, "unknown");
        Timer timer = Timer.builder("llm_call_duration_seconds")
            .description("LLM call duration")
            .tags("model", resolvedModel, "operation", resolvedOperation)
            .register(meterRegistry);
        sample.stop(timer);

        Counter.builder("llm_calls_total")
            .description("Total LLM calls")
            .tags("model", resolvedModel, "operation", resolvedOperation)
            .register(meterRegistry)
            .increment();

        if (error) {
            Counter.builder("llm_errors_total")
                .description("Total LLM errors")
                .tags("model", resolvedModel, "error_type", normalize(errorType, "unknown"))
                .register(meterRegistry)
                .increment();
        }
    }

    public void recordTokens(String model, String direction, long tokens) {
        if (tokens <= 0) {
            return;
        }
        Counter.builder("llm_tokens_total")
            .description("LLM token usage")
            .tags("model", normalize(model, "unknown"), "direction", normalize(direction, "input"))
            .register(meterRegistry)
            .increment(tokens);
    }

    public void recordCacheHit(String operation) {
        Counter.builder("llm_cache_hits_total")
            .description("LLM cache hits")
            .tags("operation", normalize(operation, "unknown"))
            .register(meterRegistry)
            .increment();
    }

    public void recordCacheMiss(String operation) {
        Counter.builder("llm_cache_misses_total")
            .description("LLM cache misses")
            .tags("operation", normalize(operation, "unknown"))
            .register(meterRegistry)
            .increment();
    }

    public void recordCallDuration(String model, String operation, Duration duration) {
        if (duration == null || duration.isNegative()) {
            return;
        }
        Timer.builder("llm_call_duration_seconds")
            .description("LLM call duration")
            .tags("model", normalize(model, "unknown"), "operation", normalize(operation, "unknown"))
            .register(meterRegistry)
            .record(duration);
    }

    private String normalize(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }
}
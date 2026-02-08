package com.advansys.legal_ai_assistant.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsConfigTest {

    @Test
    void shouldApplyCommonTags() {
        MetricsConfig config = new MetricsConfig();
        MeterRegistry registry = new SimpleMeterRegistry();

        MeterRegistryCustomizer<MeterRegistry> customizer = config.metricsCommonTags("local");
        customizer.customize(registry);

        Counter counter = Counter.builder("test_metric").register(registry);

        assertThat(counter.getId().getTag("app")).isEqualTo("legal-ai-assistant");
        assertThat(counter.getId().getTag("env")).isEqualTo("local");
    }
}
package com.advansys.legal_ai_assistant.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    public MeterRegistryCustomizer<MeterRegistry> metricsCommonTags(
        @Value("${cache.environment:${CACHE_ENV:local}}") String env
    ) {
        return registry -> registry.config().commonTags(
            "app", "legal-ai-assistant",
            "env", env
        );
    }
}
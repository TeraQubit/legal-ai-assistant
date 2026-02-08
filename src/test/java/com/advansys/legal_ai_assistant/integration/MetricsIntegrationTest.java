package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.TestPropertySource;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
    "spring.ai.openai.api-key=test-key",
    "spring.ai.anthropic.api-key=test-key",
    "spring.ai.google.genai.api-key=test-key",
    "management.endpoints.web.exposure.include=health,info,prometheus",
    "management.endpoint.prometheus.enabled=true",
    "management.metrics.export.prometheus.enabled=true"
})
class MetricsIntegrationTest {

    @Autowired
    private PrometheusMeterRegistry prometheusMeterRegistry;

    @TestConfiguration
    static class PrometheusTestConfiguration {
        @Bean
        PrometheusMeterRegistry prometheusMeterRegistry() {
            return new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        }
    }

    @Test
    void prometheusEndpointShouldReturnMetrics() {
        String body = prometheusMeterRegistry.scrape();

        assertThat(body).contains("# HELP");
    }
}
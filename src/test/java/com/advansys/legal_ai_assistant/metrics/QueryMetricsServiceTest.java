package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QueryMetricsServiceTest {

    @Test
    void shouldRecordQueryAndAnalysisMetrics() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        QueryMetricsService service = new QueryMetricsService(registry);

        service.recordQuery("chat");
        service.recordQueryDuration("chat", false, Duration.ofMillis(250));
        service.recordAnalysisJob("analysis", "COMPLETED");

        assertThat(registry.find("query_total").tag("type", "chat").counter().count()).isEqualTo(1);
        assertThat(registry.find("query_duration_seconds")
            .tags("type", "chat", "cached", "false")
            .timer().count()).isEqualTo(1);
        assertThat(registry.find("analysis_jobs_total")
            .tags("type", "analysis", "status", "COMPLETED")
            .counter().count()).isEqualTo(1);
    }

    @Test
    void shouldRecordDocumentMetrics() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        QueryMetricsService service = new QueryMetricsService(registry);

        service.recordDocumentUpload();
        service.recordDocumentEmbeddings(3, Duration.ofMillis(500));

        assertThat(registry.find("document_uploads_total").counter().count()).isEqualTo(1);
        assertThat(registry.find("document_embeddings_total").counter().count()).isEqualTo(3);
        assertThat(registry.find("document_embedding_duration_seconds").timer().count()).isEqualTo(1);
    }
}
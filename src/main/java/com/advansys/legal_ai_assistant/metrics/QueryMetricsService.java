package com.advansys.legal_ai_assistant.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class QueryMetricsService {

    private final MeterRegistry meterRegistry;

    public QueryMetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordQuery(String type) {
        Counter.builder("query_total")
            .description("Total queries")
            .tag("type", normalize(type, "unknown"))
            .register(meterRegistry)
            .increment();
    }

    public void recordQueryDuration(String type, boolean cached, Duration duration) {
        if (duration == null || duration.isNegative()) {
            return;
        }
        Timer.builder("query_duration_seconds")
            .description("Query duration")
            .tags("type", normalize(type, "unknown"), "cached", String.valueOf(cached))
            .register(meterRegistry)
            .record(duration);
    }

    public void recordAnalysisJob(String type, String status) {
        Counter.builder("analysis_jobs_total")
            .description("Analysis jobs")
            .tags("type", normalize(type, "analysis"), "status", normalize(status, "unknown"))
            .register(meterRegistry)
            .increment();
    }

    public void recordDocumentUpload() {
        Counter.builder("document_uploads_total")
            .description("Document uploads")
            .register(meterRegistry)
            .increment();
    }

    public void recordDocumentEmbeddings(long count, Duration duration) {
        if (count > 0) {
            Counter.builder("document_embeddings_total")
                .description("Document embeddings")
                .register(meterRegistry)
                .increment(count);
        }
        if (duration != null && !duration.isNegative()) {
            Timer.builder("document_embedding_duration_seconds")
                .description("Document embedding duration")
                .register(meterRegistry)
                .record(duration);
        }
    }

    private String normalize(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }

    public void recordBilingualSummary(String language) {
        Counter.builder("bilingual_summary_requests_total")
            .description("Bilingual summary requests")
            .tag("language", normalize(language, "EN"))
            .register(meterRegistry)
            .increment();
    }

    public void recordBilingualRisk(String language) {
        Counter.builder("bilingual_risk_requests_total")
            .description("Bilingual risk report requests")
            .tag("language", normalize(language, "EN"))
            .register(meterRegistry)
            .increment();
    }

    public void recordDocumentClassification(String type, String language) {
        Counter.builder("document_classification_total")
            .description("Document classification events")
            .tags("type", normalize(type, "OTHER"), "language", normalize(language, "EN"))
            .register(meterRegistry)
            .increment();
    }
}
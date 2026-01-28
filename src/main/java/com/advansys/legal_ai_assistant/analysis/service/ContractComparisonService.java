package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.engine.ContractComparisonEngine;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonJob;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonResult;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonStatus;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Orchestrates contract comparison jobs.
 */
@Service
public class ContractComparisonService {

    private static final Logger log = LoggerFactory.getLogger(ContractComparisonService.class);

    private final ContractComparisonEngine comparisonEngine;
    private final SessionDocumentStore documentStore;
    private final AnalysisResultStore resultStore;
    private final ExecutorService executorService;

    public ContractComparisonService(
            ContractComparisonEngine comparisonEngine,
            SessionDocumentStore documentStore,
            AnalysisResultStore resultStore,
            ContractAnalysisConfig config) {
        this.comparisonEngine = comparisonEngine;
        this.documentStore = documentStore;
        this.resultStore = resultStore;
        this.executorService = Executors.newFixedThreadPool(config.getThreadPoolSize());
    }

    public ComparisonJob submitComparison(String sessionId, String userId, String documentAId, String documentBId) {
        ComparisonJob job = new ComparisonJob(sessionId, documentAId, documentBId, userId);
        resultStore.addComparisonJob(job);

        CompletableFuture.runAsync(() -> runComparison(job), executorService)
            .exceptionally(ex -> {
                log.error("Comparison job '{}' failed: {}", job.getId(), ex.getMessage(), ex);
                job.setStatus(ComparisonStatus.FAILED);
                job.setErrorMessage(ex.getMessage());
                job.setCompletedAt(Instant.now());
                resultStore.updateComparisonJob(sessionId, job);
                return null;
            });

        return job;
    }

    public ComparisonJob getJob(String sessionId, String userId, UUID jobId) {
        return resultStore.getComparisonJob(sessionId, userId, jobId);
    }

    public List<ComparisonJob> getJobs(String sessionId, String userId) {
        return resultStore.getComparisonJobs(sessionId, userId);
    }

    private ComparisonResult runComparison(ComparisonJob job) {
        job.setStatus(ComparisonStatus.IN_PROGRESS);
        job.setStartedAt(Instant.now());
        resultStore.updateComparisonJob(job.getSessionId(), job);

        SessionDocument docA = documentStore.getDocument(job.getSessionId(), job.getUserId(), job.getDocumentAId());
        SessionDocument docB = documentStore.getDocument(job.getSessionId(), job.getUserId(), job.getDocumentBId());
        if (docA == null || docB == null) {
            throw new IllegalArgumentException("One or both documents not found");
        }

        ComparisonResult result = comparisonEngine.compare(
            docA.getExtractedText() == null ? "" : docA.getExtractedText(),
            docB.getExtractedText() == null ? "" : docB.getExtractedText()
        );

        job.setResult(result);
        job.setStatus(ComparisonStatus.COMPLETED);
        job.setCompletedAt(Instant.now());
        resultStore.updateComparisonJob(job.getSessionId(), job);
        return result;
    }

    @PreDestroy
    public void shutdown() {
        executorService.shutdown();
    }
}

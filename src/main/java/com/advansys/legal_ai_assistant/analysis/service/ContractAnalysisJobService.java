package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;
import com.advansys.legal_ai_assistant.analysis.model.StageStatus;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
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
 * Manages asynchronous contract analysis jobs.
 */
@Service
public class ContractAnalysisJobService {

    private static final Logger log = LoggerFactory.getLogger(ContractAnalysisJobService.class);

    private final ContractAnalysisService analysisService;
    private final AnalysisResultStore resultStore;
    private final ExecutorService executorService;

    public ContractAnalysisJobService(
            ContractAnalysisService analysisService,
            AnalysisResultStore resultStore,
            ContractAnalysisConfig config) {
        this.analysisService = analysisService;
        this.resultStore = resultStore;
        this.executorService = Executors.newFixedThreadPool(config.getThreadPoolSize());
    }

    public AnalysisJob submitAnalysis(String sessionId, String documentId, String userId) {
        AnalysisJob job = new AnalysisJob(sessionId, documentId, userId);
        resultStore.addJob(job);

        CompletableFuture.supplyAsync(() -> runAnalysis(job), executorService)
            .exceptionally(ex -> {
                log.error("Analysis job '{}' failed: {}", job.getId(), ex.getMessage(), ex);
                job.setStatus(AnalysisStatus.FAILED);
                job.setErrorMessage(ex.getMessage());
                job.setCompletedAt(Instant.now());
                resultStore.updateJob(sessionId, job);
                return null;
            });

        return job;
    }

    public AnalysisJob getJob(String sessionId, String userId, UUID jobId) {
        return resultStore.getJob(sessionId, userId, jobId);
    }

    public List<AnalysisJob> getJobs(String sessionId, String userId) {
        return resultStore.getJobs(sessionId, userId);
    }

    private AnalysisResult runAnalysis(AnalysisJob job) {
        job.setStatus(AnalysisStatus.IN_PROGRESS);
        job.setStartedAt(Instant.now());
        resultStore.updateJob(job.getSessionId(), job);

        AnalysisResult result = analysisService.analyzeContract(job.getSessionId(), job.getUserId(), job.getDocumentId(), job);
        job.setResult(result);

        boolean hasFailures = job.getStageResults().values().stream()
            .anyMatch(stage -> stage.status() == StageStatus.FAILED);
        if (hasFailures) {
            job.setStatus(AnalysisStatus.PARTIALLY_COMPLETED);
            job.setErrorMessage("One or more analysis stages failed");
        } else {
            job.setStatus(AnalysisStatus.COMPLETED);
        }
        job.setCompletedAt(Instant.now());
        resultStore.updateJob(job.getSessionId(), job);
        return result;
    }

    @PreDestroy
    public void shutdown() {
        executorService.shutdown();
    }
}

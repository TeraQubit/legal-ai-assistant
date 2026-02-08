package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStage;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;
import com.advansys.legal_ai_assistant.analysis.model.StageResult;
import com.advansys.legal_ai_assistant.analysis.model.StageStatus;
import com.advansys.legal_ai_assistant.analysis.service.AnalysisResultStore;
import com.advansys.legal_ai_assistant.analysis.service.ContractAnalysisJobService;
import com.advansys.legal_ai_assistant.cache.model.AnalysisCacheEntry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class CachedAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(CachedAnalysisService.class);
    private static final String DEFAULT_ANALYSIS_TYPE = "FULL";
    private static final Duration ANALYSIS_TTL = Duration.ofDays(7);

    private final ContractAnalysisJobService analysisJobService;
    private final AnalysisResultStore resultStore;
    private final RedisCacheService cacheService;

    public CachedAnalysisService(ContractAnalysisJobService analysisJobService,
                                 AnalysisResultStore resultStore,
                                 RedisCacheService cacheService) {
        this.analysisJobService = analysisJobService;
        this.resultStore = resultStore;
        this.cacheService = cacheService;
    }

    public AnalysisJob submitAnalysis(String sessionId, String documentId, String userId) {
        boolean clearCorrelationId = ensureCorrelationId();
        applyMdcContext(sessionId, userId);
        try {
            String cacheKey = buildCacheKey(documentId, DEFAULT_ANALYSIS_TYPE);
            Optional<AnalysisCacheEntry> cached = cacheService.get(CacheNames.ANALYSIS, cacheKey, AnalysisCacheEntry.class);
            if (cached.isPresent() && cached.get().result() != null) {
                log.debug("Cache hit for analysis {}", cacheKey);
                return createCachedJob(sessionId, documentId, userId, cached.get());
            }
            return analysisJobService.submitAnalysis(sessionId, documentId, userId);
        } finally {
            clearMdcContext(clearCorrelationId);
        }
    }

    public AnalysisJob getJob(String sessionId, String userId, UUID jobId) {
        boolean clearCorrelationId = ensureCorrelationId();
        applyMdcContext(sessionId, userId);
        try {
            AnalysisJob job = analysisJobService.getJob(sessionId, userId, jobId);
            cacheIfCompleted(job);
            return job;
        } finally {
            clearMdcContext(clearCorrelationId);
        }
    }

    public List<AnalysisJob> getJobs(String sessionId, String userId) {
        boolean clearCorrelationId = ensureCorrelationId();
        applyMdcContext(sessionId, userId);
        try {
            List<AnalysisJob> jobs = analysisJobService.getJobs(sessionId, userId);
            jobs.forEach(this::cacheIfCompleted);
            return jobs;
        } finally {
            clearMdcContext(clearCorrelationId);
        }
    }

    private AnalysisJob createCachedJob(String sessionId, String documentId, String userId, AnalysisCacheEntry entry) {
        AnalysisJob job = new AnalysisJob(sessionId, documentId, userId);
        Instant now = Instant.now();
        job.setStatus(AnalysisStatus.COMPLETED);
        job.setStartedAt(now);
        job.setCompletedAt(now);
        job.setResult(entry.result());
        for (AnalysisStage stage : AnalysisStage.values()) {
            job.updateStageResult(new StageResult(stage, StageStatus.SUCCESS, now, now, 0L, null));
        }
        resultStore.addJob(job);
        return job;
    }

    private void cacheIfCompleted(AnalysisJob job) {
        if (job == null || job.getStatus() != AnalysisStatus.COMPLETED || job.getResult() == null) {
            return;
        }
        String cacheKey = buildCacheKey(job.getDocumentId(), DEFAULT_ANALYSIS_TYPE);
        Optional<AnalysisCacheEntry> cached = cacheService.get(CacheNames.ANALYSIS, cacheKey, AnalysisCacheEntry.class);
        if (cached.isPresent()) {
            return;
        }
        long computationTimeMs = computeDuration(job.getStartedAt(), job.getCompletedAt());
        AnalysisCacheEntry entry = new AnalysisCacheEntry(
            job.getDocumentId(),
            DEFAULT_ANALYSIS_TYPE,
            Instant.now(),
            job.getResult(),
            computationTimeMs
        );
        cacheService.put(CacheNames.ANALYSIS, cacheKey, entry, ANALYSIS_TTL);
        log.debug("Cached analysis result for key {}", cacheKey);
    }

    private String buildCacheKey(String documentId, String analysisType) {
        return documentId + ":" + analysisType;
    }

    private long computeDuration(Instant start, Instant end) {
        if (start == null || end == null) {
            return 0L;
        }
        return Math.max(0L, end.toEpochMilli() - start.toEpochMilli());
    }

    private boolean ensureCorrelationId() {
        if (MDC.get("correlationId") == null) {
            MDC.put("correlationId", UUID.randomUUID().toString());
            return true;
        }
        return false;
    }

    private void applyMdcContext(String sessionId, String userId) {
        if (userId != null) {
            MDC.put("userId", userId);
        }
        if (sessionId != null) {
            MDC.put("sessionId", sessionId);
        }
    }

    private void clearMdcContext(boolean clearCorrelationId) {
        MDC.remove("userId");
        MDC.remove("sessionId");
        if (clearCorrelationId) {
            MDC.remove("correlationId");
        }
    }
}

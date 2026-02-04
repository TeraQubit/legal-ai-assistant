package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks an async analysis job and its results.
 */
public class AnalysisJob implements Serializable {

    private final UUID id;
    private final String sessionId;
    private final String documentId;
    private final String userId;
    private final Map<AnalysisStage, StageResult> stageResults = new ConcurrentHashMap<>();

    private AnalysisStatus status;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private AnalysisResult result;
    private String errorMessage;

    public AnalysisJob(String sessionId, String documentId, String userId) {
        this.id = UUID.randomUUID();
        this.sessionId = sessionId;
        this.documentId = documentId;
        this.userId = userId;
        this.status = AnalysisStatus.PENDING;
        this.createdAt = Instant.now();
        for (AnalysisStage stage : AnalysisStage.values()) {
            stageResults.put(stage, StageResult.pending(stage));
        }
    }

    public UUID getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getDocumentId() {
        return documentId;
    }

    public String getUserId() {
        return userId;
    }

    public Map<AnalysisStage, StageResult> getStageResults() {
        return stageResults;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public void setStatus(AnalysisStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public AnalysisResult getResult() {
        return result;
    }

    public void setResult(AnalysisResult result) {
        this.result = result;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void updateStageResult(StageResult stageResult) {
        if (stageResult != null) {
            stageResults.put(stageResult.stage(), stageResult);
        }
    }
}

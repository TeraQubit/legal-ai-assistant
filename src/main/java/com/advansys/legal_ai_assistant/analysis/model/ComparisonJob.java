package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Tracks an async comparison job.
 */
public class ComparisonJob implements Serializable {

    private final UUID id;
    private final String sessionId;
    private final String documentAId;
    private final String documentBId;
    private final String userId;

    private ComparisonStatus status;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private ComparisonResult result;
    private String errorMessage;

    public ComparisonJob(String sessionId, String documentAId, String documentBId, String userId) {
        this.id = UUID.randomUUID();
        this.sessionId = sessionId;
        this.documentAId = documentAId;
        this.documentBId = documentBId;
        this.userId = userId;
        this.status = ComparisonStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getDocumentAId() {
        return documentAId;
    }

    public String getDocumentBId() {
        return documentBId;
    }

    public String getUserId() {
        return userId;
    }

    public ComparisonStatus getStatus() {
        return status;
    }

    public void setStatus(ComparisonStatus status) {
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

    public ComparisonResult getResult() {
        return result;
    }

    public void setResult(ComparisonResult result) {
        this.result = result;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}

package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Response for analysis job creation.
 */
public record AnalysisJobResponse(
    UUID jobId,
    AnalysisStatus status,
    String documentId,
    Instant createdAt,
    String message
) {
}

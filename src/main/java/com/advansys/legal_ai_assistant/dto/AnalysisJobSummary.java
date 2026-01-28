package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Summary of analysis jobs for session listing.
 */
public record AnalysisJobSummary(
    UUID jobId,
    AnalysisStatus status,
    String documentId,
    Instant createdAt,
    Instant completedAt
) {
}

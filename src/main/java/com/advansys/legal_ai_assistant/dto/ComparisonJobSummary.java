package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.ComparisonStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Summary of comparison jobs for session listing.
 */
public record ComparisonJobSummary(
    UUID jobId,
    ComparisonStatus status,
    String documentAId,
    String documentBId,
    Instant createdAt,
    Instant completedAt
) {
}

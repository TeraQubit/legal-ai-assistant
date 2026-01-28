package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.ComparisonStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Lightweight status response for comparison jobs.
 */
public record ComparisonStatusResponse(
    UUID jobId,
    ComparisonStatus status,
    Instant createdAt,
    Instant completedAt,
    String errorMessage
) {
}

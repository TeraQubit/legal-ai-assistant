package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.ComparisonStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Response for comparison job creation.
 */
public record ComparisonJobResponse(
    UUID jobId,
    ComparisonStatus status,
    String documentAId,
    String documentBId,
    Instant createdAt,
    String message
) {
}

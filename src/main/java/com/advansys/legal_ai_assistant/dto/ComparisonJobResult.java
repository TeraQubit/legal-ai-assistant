package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.ComparisonResult;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Full comparison job result response.
 */
public record ComparisonJobResult(
    UUID jobId,
    ComparisonStatus status,
    String documentAId,
    String documentBId,
    String documentAName,
    String documentBName,
    Instant createdAt,
    Instant completedAt,
    ComparisonResult result,
    String errorMessage
) {
}

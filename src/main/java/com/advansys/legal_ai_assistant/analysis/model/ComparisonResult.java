package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;

/**
 * Result of comparing two contracts.
 */
public record ComparisonResult(
    List<DocumentDifference> differences,
    ComparisonSummary summary,
    Instant comparedAt
) implements Serializable {
}

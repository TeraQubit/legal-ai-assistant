package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/**
 * Extracted contract clause.
 */
public record Clause(
    UUID id,
    ClauseType type,
    String text,
    int startPosition,
    int endPosition,
    Integer pageNumber,
    ConfidenceLevel confidence,
    List<Clause> subClauses
) implements Serializable {
}

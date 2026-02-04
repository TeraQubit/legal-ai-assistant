package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.UUID;

/**
 * Difference between two documents.
 */
public record DocumentDifference(
    UUID id,
    Integer lineNumberA,
    Integer lineNumberB,
    DifferenceType type,
    String originalText,
    String modifiedText,
    ClauseType affectedClauseType,
    RiskImpact riskImpact,
    String riskExplanation,
    ChangeSignificance significance
) implements Serializable {
}

package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/**
 * Risk assessment for a clause.
 */
public record ClauseRisk(
    UUID clauseId,
    ClauseType clauseType,
    int riskScore,
    RiskSeverity severity,
    List<String> riskFactors
) implements Serializable {
}

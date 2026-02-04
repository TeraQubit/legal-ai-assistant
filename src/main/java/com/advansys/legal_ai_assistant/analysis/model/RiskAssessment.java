package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;

/**
 * Aggregate risk assessment for a contract.
 */
public record RiskAssessment(
    int overallScore,
    RiskSeverity overallSeverity,
    List<ClauseRisk> clauseRisks,
    List<RiskItem> items,
    List<String> missingProtections,
    String summary
) implements Serializable {
}

package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;

/**
 * Aggregated analysis outputs.
 */
public record AnalysisResult(
    List<Clause> clauses,
    RiskAssessment riskAssessment,
    ContractMetadata metadata,
    ContractInsight insight
) implements Serializable {
}

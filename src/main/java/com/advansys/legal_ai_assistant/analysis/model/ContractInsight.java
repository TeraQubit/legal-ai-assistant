package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * AI-generated insights for a contract.
 */
public record ContractInsight(
    String executiveSummary,
    List<Finding> keyFindings,
    List<Recommendation> recommendations,
    Map<String, List<String>> partyObligations,
    List<CriticalDate> criticalDates,
    List<String> negotiationPoints
) implements Serializable {
}

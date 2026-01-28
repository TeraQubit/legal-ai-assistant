package com.advansys.legal_ai_assistant.analysis.model;

/**
 * Risk item with severity and recommendation.
 */
public record RiskItem(
    String title,
    String description,
    RiskSeverity severity,
    String recommendation
) {
}

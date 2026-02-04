package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;

/**
 * Risk item with severity and recommendation.
 */
public record RiskItem(
    String title,
    String description,
    RiskSeverity severity,
    String recommendation
) implements Serializable {
}

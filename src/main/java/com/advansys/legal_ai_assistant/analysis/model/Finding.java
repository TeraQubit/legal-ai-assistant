package com.advansys.legal_ai_assistant.analysis.model;

import java.util.List;

/**
 * Key finding from analysis.
 */
public record Finding(
    String title,
    String description,
    RiskSeverity severity,
    List<ClauseType> relatedClauseTypes
) {
}

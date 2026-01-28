package com.advansys.legal_ai_assistant.analysis.model;

import java.util.List;

/**
 * Recommendation generated from analysis.
 */
public record Recommendation(
    String title,
    String description,
    Priority priority,
    List<String> actionItems
) {
}

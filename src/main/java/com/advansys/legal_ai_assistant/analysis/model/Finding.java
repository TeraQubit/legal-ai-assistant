package com.advansys.legal_ai_assistant.analysis.model;

import java.util.List;
import java.io.Serializable;

/**
 * Key finding from analysis.
 */
public record Finding(
    String title,
    String description,
    Priority priority,
    List<ClauseType> relatedClauseTypes
) implements Serializable {
}

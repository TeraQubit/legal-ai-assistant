package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;

/**
 * Summary for document comparison results.
 */
public record ComparisonSummary(
    int totalDifferences,
    int additions,
    int deletions,
    int modifications,
    int favorableChanges,
    int unfavorableChanges,
    int neutralChanges,
    int majorChanges,
    int minorChanges,
    int cosmeticChanges,
    List<ClauseType> affectedClauseTypes,
    String overallAssessment
) implements Serializable {
}

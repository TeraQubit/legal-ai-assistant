package com.advansys.legal_ai_assistant.analysis.model;

/**
 * Confidence level derived from a 0-1 score.
 */
public enum ConfidenceLevel {
    HIGH(0.85, 1.0),
    MEDIUM(0.60, 0.84),
    LOW(0.0, 0.59);

    private final double minScore;
    private final double maxScore;

    ConfidenceLevel(double minScore, double maxScore) {
        this.minScore = minScore;
        this.maxScore = maxScore;
    }

    public double getMinScore() {
        return minScore;
    }

    public double getMaxScore() {
        return maxScore;
    }

    public static ConfidenceLevel fromScore(double score) {
        for (ConfidenceLevel level : values()) {
            if (score >= level.minScore && score <= level.maxScore) {
                return level;
            }
        }
        return LOW;
    }
}

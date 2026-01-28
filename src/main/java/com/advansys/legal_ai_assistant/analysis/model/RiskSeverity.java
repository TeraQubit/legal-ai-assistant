package com.advansys.legal_ai_assistant.analysis.model;

/**
 * Risk severity derived from a 0-100 score.
 */
public enum RiskSeverity {
    CRITICAL(76, 100),
    HIGH(51, 75),
    MEDIUM(26, 50),
    LOW(0, 25);

    private final int minScore;
    private final int maxScore;

    RiskSeverity(int minScore, int maxScore) {
        this.minScore = minScore;
        this.maxScore = maxScore;
    }

    public int getMinScore() {
        return minScore;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public static RiskSeverity fromScore(int score) {
        for (RiskSeverity severity : values()) {
            if (score >= severity.minScore && score <= severity.maxScore) {
                return severity;
            }
        }
        return LOW;
    }
}

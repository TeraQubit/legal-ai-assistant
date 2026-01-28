package com.advansys.legal_ai_assistant.analysis.model;

import java.time.Instant;

/**
 * Result metadata for a single analysis stage.
 */
public record StageResult(
    AnalysisStage stage,
    StageStatus status,
    Instant startedAt,
    Instant completedAt,
    long durationMs,
    String errorMessage
) {
    public static StageResult pending(AnalysisStage stage) {
        return new StageResult(stage, StageStatus.PENDING, null, null, 0L, null);
    }
}

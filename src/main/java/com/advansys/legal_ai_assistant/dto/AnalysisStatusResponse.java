package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisStage;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;
import com.advansys.legal_ai_assistant.analysis.model.StageResult;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight status response for analysis jobs.
 */
public record AnalysisStatusResponse(
    UUID jobId,
    AnalysisStatus status,
    Instant createdAt,
    Instant startedAt,
    Instant completedAt,
    Map<AnalysisStage, StageResult> stageStatuses,
    String errorMessage
) {
}

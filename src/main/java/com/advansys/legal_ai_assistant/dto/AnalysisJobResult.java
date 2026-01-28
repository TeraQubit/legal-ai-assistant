package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStage;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;
import com.advansys.legal_ai_assistant.analysis.model.StageResult;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Full analysis job result response.
 */
public record AnalysisJobResult(
    UUID jobId,
    AnalysisStatus status,
    String documentId,
    String documentName,
    Instant createdAt,
    Instant completedAt,
    Map<AnalysisStage, StageResult> stageStatuses,
    AnalysisResult result,
    String errorMessage
) {
}

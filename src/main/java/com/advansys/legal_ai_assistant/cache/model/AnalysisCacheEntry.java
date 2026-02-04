package com.advansys.legal_ai_assistant.cache.model;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import java.io.Serializable;
import java.time.Instant;

public record AnalysisCacheEntry(
    String documentId,
    String analysisType,
    Instant cachedAt,
    AnalysisResult result,
    long computationTimeMs
) implements Serializable {
}

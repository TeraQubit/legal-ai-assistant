package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.engine.ClauseExtractionEngine;
import com.advansys.legal_ai_assistant.analysis.engine.InsightGenerationEngine;
import com.advansys.legal_ai_assistant.analysis.engine.MetadataExtractionEngine;
import com.advansys.legal_ai_assistant.analysis.engine.RiskScoringEngine;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStage;
import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ContractInsight;
import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import com.advansys.legal_ai_assistant.analysis.model.StageResult;
import com.advansys.legal_ai_assistant.analysis.model.StageStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * Orchestrates contract analysis stages.
 */
@Service
public class ContractAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ContractAnalysisService.class);

    private final ClauseExtractionEngine clauseEngine;
    private final RiskScoringEngine riskEngine;
    private final MetadataExtractionEngine metadataEngine;
    private final InsightGenerationEngine insightEngine;
    private final SessionDocumentStore documentStore;

    public ContractAnalysisService(
            ClauseExtractionEngine clauseEngine,
            RiskScoringEngine riskEngine,
            MetadataExtractionEngine metadataEngine,
            InsightGenerationEngine insightEngine,
            SessionDocumentStore documentStore) {
        this.clauseEngine = clauseEngine;
        this.riskEngine = riskEngine;
        this.metadataEngine = metadataEngine;
        this.insightEngine = insightEngine;
        this.documentStore = documentStore;
    }

    public AnalysisResult analyzeContract(String sessionId, String userId, String documentId, AnalysisJob job) {
        SessionDocument document = documentStore.getDocument(sessionId, userId, documentId);
        if (document == null) {
            throw new IllegalArgumentException("Document not found: " + documentId);
        }
        String rawText = document.getExtractedText();
        final String contractText = rawText == null ? "" : rawText;

        List<Clause> extractedClauses = runStage(job, AnalysisStage.CLAUSE_EXTRACTION,
            () -> clauseEngine.extractClauses(contractText));
        final List<Clause> clauses = extractedClauses == null ? List.of() : extractedClauses;

        RiskAssessment riskAssessment = runStage(job, AnalysisStage.RISK_SCORING,
            () -> riskEngine.scoreRisks(clauses, contractText));

        ContractMetadata metadata = runStage(job, AnalysisStage.METADATA_EXTRACTION,
            () -> metadataEngine.extractMetadata(contractText));

        ContractInsight insight = runStage(job, AnalysisStage.INSIGHT_GENERATION,
            () -> insightEngine.generateInsights(clauses, riskAssessment, metadata));

        return new AnalysisResult(clauses, riskAssessment, metadata, insight);
    }

    private <T> T runStage(AnalysisJob job, AnalysisStage stage, StageSupplier<T> supplier) {
        if (job == null) {
            return supplier.get();
        }
        Instant start = Instant.now();
        job.updateStageResult(new StageResult(stage, StageStatus.IN_PROGRESS, start, null, 0L, null));
        try {
            T result = supplier.get();
            Instant end = Instant.now();
            job.updateStageResult(new StageResult(stage, StageStatus.SUCCESS, start, end,
                end.toEpochMilli() - start.toEpochMilli(), null));
            return result;
        } catch (Exception ex) {
            Instant end = Instant.now();
            job.updateStageResult(new StageResult(stage, StageStatus.FAILED, start, end,
                end.toEpochMilli() - start.toEpochMilli(), ex.getMessage()));
            log.error("Analysis stage '{}' failed: {}", stage, ex.getMessage(), ex);
            return null;
        }
    }

    @FunctionalInterface
    private interface StageSupplier<T> {
        T get();
    }
}

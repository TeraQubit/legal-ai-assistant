package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.engine.ClauseExtractionEngine;
import com.advansys.legal_ai_assistant.analysis.engine.InsightGenerationEngine;
import com.advansys.legal_ai_assistant.analysis.engine.MetadataExtractionEngine;
import com.advansys.legal_ai_assistant.analysis.engine.RiskScoringEngine;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ContractInsight;
import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import com.advansys.legal_ai_assistant.analysis.model.RiskAssessment;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ContractAnalysisServiceTest {

    @Test
    void analyzeContract_shouldRunStagesAndReturnResult() {
        ClauseExtractionEngine clauseEngine = Mockito.mock(ClauseExtractionEngine.class);
        RiskScoringEngine riskEngine = Mockito.mock(RiskScoringEngine.class);
        MetadataExtractionEngine metadataEngine = Mockito.mock(MetadataExtractionEngine.class);
        InsightGenerationEngine insightEngine = Mockito.mock(InsightGenerationEngine.class);
        SessionDocumentStore documentStore = Mockito.mock(SessionDocumentStore.class);

        SessionDocument document = new SessionDocument("session-1", "doc.pdf", "application/pdf", 1000);
        document.setId("doc-1");
        document.setUserId("user-1");
        document.setExtractedText("Sample contract text");

        when(documentStore.getDocument("session-1", "user-1", "doc-1")).thenReturn(document);

        List<Clause> clauses = List.of();
        RiskAssessment risk = new RiskAssessment(0, null, List.of(), List.of(), List.of(), "summary");
        ContractMetadata metadata = new ContractMetadata(List.of(), null, null, List.of());
        ContractInsight insight = new ContractInsight("summary", List.of(), List.of(), java.util.Map.of(), List.of(), List.of());

        when(clauseEngine.extractClauses(anyString())).thenReturn(clauses);
        when(riskEngine.scoreRisks(any(), anyString())).thenReturn(risk);
        when(metadataEngine.extractMetadata(anyString())).thenReturn(metadata);
        when(insightEngine.generateInsights(any(), any(), any())).thenReturn(insight);

        ContractAnalysisService service = new ContractAnalysisService(
            clauseEngine, riskEngine, metadataEngine, insightEngine, documentStore);

        AnalysisJob job = new AnalysisJob("session-1", "doc-1", "user-1");
        AnalysisResult result = service.analyzeContract("session-1", "user-1", "doc-1", job);

        assertEquals(risk, result.riskAssessment());
        assertEquals(metadata, result.metadata());
        assertEquals(insight, result.insight());
    }
}

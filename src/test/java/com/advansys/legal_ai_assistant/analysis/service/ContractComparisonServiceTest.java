package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.engine.ContractComparisonEngine;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonJob;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonResult;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ContractComparisonServiceTest {

    private ContractComparisonService comparisonService;

    @AfterEach
    void tearDown() {
        if (comparisonService != null) {
            comparisonService.shutdown();
        }
    }

    @Test
    void submitComparison_shouldCreateJobAndStoreResult() throws Exception {
        ContractComparisonEngine engine = Mockito.mock(ContractComparisonEngine.class);
        SessionDocumentStore documentStore = Mockito.mock(SessionDocumentStore.class);
        AnalysisResultStore resultStore = new AnalysisResultStore();
        ContractAnalysisConfig config = new ContractAnalysisConfig();

        SessionDocument docA = new SessionDocument("session-1", "a.pdf", "application/pdf", 10);
        docA.setId("doc-a");
        docA.setUserId("user-1");
        docA.setExtractedText("Doc A");

        SessionDocument docB = new SessionDocument("session-1", "b.pdf", "application/pdf", 10);
        docB.setId("doc-b");
        docB.setUserId("user-1");
        docB.setExtractedText("Doc B");

        when(documentStore.getDocument("session-1", "user-1", "doc-a")).thenReturn(docA);
        when(documentStore.getDocument("session-1", "user-1", "doc-b")).thenReturn(docB);

        ComparisonResult result = new ComparisonResult(java.util.List.of(), null, Instant.now());
        when(engine.compare(anyString(), anyString())).thenReturn(result);

        comparisonService = new ContractComparisonService(engine, documentStore, resultStore, config);

        ComparisonJob job = comparisonService.submitComparison("session-1", "user-1", "doc-a", "doc-b");
        assertNotNull(job.getId());

        Thread.sleep(100);

        ComparisonJob stored = resultStore.getComparisonJob("session-1", "user-1", job.getId());
        assertNotNull(stored);
        assertEquals(result, stored.getResult());
    }
}

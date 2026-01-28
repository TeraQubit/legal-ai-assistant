package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.config.ContractAnalysisConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ContractAnalysisJobServiceTest {

    private ContractAnalysisJobService jobService;

    @AfterEach
    void tearDown() {
        if (jobService != null) {
            jobService.shutdown();
        }
    }

    @Test
    void submitAnalysis_shouldCreateJobAndStoreResult() throws Exception {
        ContractAnalysisService analysisService = Mockito.mock(ContractAnalysisService.class);
        AnalysisResultStore store = new AnalysisResultStore();
        ContractAnalysisConfig config = new ContractAnalysisConfig();

        AnalysisResult result = new AnalysisResult(null, null, null, null);
        when(analysisService.analyzeContract(anyString(), anyString(), anyString(), any())).thenReturn(result);

        jobService = new ContractAnalysisJobService(analysisService, store, config);
        AnalysisJob job = jobService.submitAnalysis("session-1", "doc-1", "user-1");

        assertNotNull(job.getId());

        // wait briefly for async completion
        Thread.sleep(100);

        AnalysisJob stored = store.getJob("session-1", "user-1", job.getId());
        assertNotNull(stored);
        assertEquals(result, stored.getResult());
    }
}

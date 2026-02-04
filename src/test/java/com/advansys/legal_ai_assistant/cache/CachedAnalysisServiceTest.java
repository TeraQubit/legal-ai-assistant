package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisStatus;
import com.advansys.legal_ai_assistant.analysis.service.AnalysisResultStore;
import com.advansys.legal_ai_assistant.analysis.service.ContractAnalysisJobService;
import com.advansys.legal_ai_assistant.cache.model.AnalysisCacheEntry;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CachedAnalysisServiceTest {

    @Mock
    private ContractAnalysisJobService analysisJobService;

    @Mock
    private RedisCacheService cacheService;

    @Test
    void submitAnalysis_shouldReturnCachedJobWhenAvailable() {
        AnalysisResult result = new AnalysisResult(List.of(), null, null, null);
        AnalysisCacheEntry cacheEntry = new AnalysisCacheEntry(
            "doc-1",
            "FULL",
            Instant.now(),
            result,
            1200L
        );
        when(cacheService.get(eq(CacheNames.ANALYSIS), anyString(), eq(AnalysisCacheEntry.class)))
            .thenReturn(Optional.of(cacheEntry));

        AnalysisResultStore store = new AnalysisResultStore();
        CachedAnalysisService service = new CachedAnalysisService(analysisJobService, store, cacheService);

        AnalysisJob job = service.submitAnalysis("session", "doc-1", "user");

        assertThat(job.getStatus()).isEqualTo(AnalysisStatus.COMPLETED);
        assertThat(job.getResult()).isEqualTo(result);
        verify(analysisJobService, never()).submitAnalysis(anyString(), anyString(), anyString());
    }

    @Test
    void getJob_shouldCacheCompletedResults() {
        AnalysisResult result = new AnalysisResult(List.of(), null, null, null);
        AnalysisJob job = new AnalysisJob("session", "doc-1", "user");
        job.setStatus(AnalysisStatus.COMPLETED);
        job.setResult(result);
        job.setStartedAt(Instant.now().minusSeconds(10));
        job.setCompletedAt(Instant.now());
        when(analysisJobService.getJob(eq("session"), eq("user"), any(UUID.class))).thenReturn(job);
        when(cacheService.get(eq(CacheNames.ANALYSIS), anyString(), eq(AnalysisCacheEntry.class)))
            .thenReturn(Optional.empty());

        AnalysisResultStore store = new AnalysisResultStore();
        CachedAnalysisService service = new CachedAnalysisService(analysisJobService, store, cacheService);

        AnalysisJob resolved = service.getJob("session", "user", UUID.randomUUID());

        assertThat(resolved).isEqualTo(job);
        ArgumentCaptor<AnalysisCacheEntry> captor = ArgumentCaptor.forClass(AnalysisCacheEntry.class);
        verify(cacheService).put(eq(CacheNames.ANALYSIS), anyString(), captor.capture(), any());
        assertThat(captor.getValue().result()).isEqualTo(result);
    }
}

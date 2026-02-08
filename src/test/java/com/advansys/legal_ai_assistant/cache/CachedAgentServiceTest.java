package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.agent.AgentResponse;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.cache.model.QueryCacheEntry;
import com.advansys.legal_ai_assistant.metrics.LlmMetricsService;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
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
class CachedAgentServiceTest {

    @Mock
    private RedisCacheService cacheService;

    @Mock
    private DistributedLockService lockService;

    @Mock
    private CacheKeyGenerator cacheKeyGenerator;

    @Mock
    private LlmMetricsService llmMetricsService;

    @Test
    void getOrCompute_shouldReturnCachedResponse() {
        QueryCacheEntry entry = new QueryCacheEntry(
            "hash",
            "normalized",
            "cached response",
            AgentType.GENERAL_LEGAL.name(),
            Instant.now(),
            2L,
            Instant.now()
        );
        when(cacheService.get(eq(CacheNames.QUERY), anyString(), eq(QueryCacheEntry.class)))
            .thenReturn(Optional.of(entry));

        CachedAgentService service = new CachedAgentService(cacheService, lockService, cacheKeyGenerator, llmMetricsService);
        AtomicBoolean called = new AtomicBoolean(false);

        AgentResponse response = service.getOrCompute("question", () -> {
            called.set(true);
            return AgentResponse.success("new", AgentType.GENERAL_LEGAL);
        });

        assertThat(response.content()).isEqualTo("cached response");
        assertThat(called).isFalse();
        verify(lockService, never()).tryLock(anyString(), any());
    }

    @Test
    void getOrCompute_shouldCacheResponseWhenLockAcquired() {
        when(cacheService.get(eq(CacheNames.QUERY), anyString(), eq(QueryCacheEntry.class)))
            .thenReturn(Optional.empty());
        when(cacheKeyGenerator.generate(eq(CacheNames.LOCK), anyString(), anyString()))
            .thenReturn("lock-key");
        when(lockService.tryLock(eq("lock-key"), any())).thenReturn(Optional.of("lock-id"));

        CachedAgentService service = new CachedAgentService(cacheService, lockService, cacheKeyGenerator, llmMetricsService);

        AgentResponse response = service.getOrCompute("question", () -> AgentResponse.success("answer", AgentType.GENERAL_LEGAL));

        assertThat(response.content()).isEqualTo("answer");
        ArgumentCaptor<QueryCacheEntry> captor = ArgumentCaptor.forClass(QueryCacheEntry.class);
        verify(cacheService).put(eq(CacheNames.QUERY), anyString(), captor.capture(), any());
        assertThat(captor.getValue().response()).isEqualTo("answer");
    }
}

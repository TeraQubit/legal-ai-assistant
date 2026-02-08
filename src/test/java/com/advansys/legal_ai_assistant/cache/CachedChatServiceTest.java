package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.ChatCacheEntry;
import com.advansys.legal_ai_assistant.metrics.LlmMetricsService;
import com.advansys.legal_ai_assistant.service.AgentOrchestratorService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CachedChatServiceTest {

    @Mock
    private AgentOrchestratorService orchestratorService;

    @Mock
    private RedisCacheService cacheService;

    @Mock
    private LlmMetricsService llmMetricsService;

    @Test
    void streamChat_shouldReturnCachedResponseOnHit() {
        UUID userId = UUID.randomUUID();
        ChatCacheEntry entry = new ChatCacheEntry(
            "hash",
            "hello",
            "cached response",
            "GENERAL_LEGAL",
            0,
            Instant.now(),
            1L
        );
        when(cacheService.get(eq(CacheNames.CHAT), anyString(), eq(ChatCacheEntry.class)))
            .thenReturn(Optional.of(entry));

        CachedChatService service = new CachedChatService(orchestratorService, cacheService, llmMetricsService);

        StepVerifier.create(service.streamChat("session", userId, "hello"))
            .expectNext("cached response")
            .verifyComplete();

        verify(orchestratorService, never()).streamRequest(anyString(), any(UUID.class), anyString());
    }

    @Test
    void streamChat_shouldCacheResponseOnMiss() {
        UUID userId = UUID.randomUUID();
        when(cacheService.get(eq(CacheNames.CHAT), anyString(), eq(ChatCacheEntry.class)))
            .thenReturn(Optional.empty());
        when(orchestratorService.streamRequest(eq("session"), eq(userId), eq("hello")))
            .thenReturn(Flux.just("Hello ", "World"));
        when(orchestratorService.getRouteForQuery(eq("hello")))
            .thenReturn(com.advansys.legal_ai_assistant.agent.AgentType.GENERAL_LEGAL);

        CachedChatService service = new CachedChatService(orchestratorService, cacheService, llmMetricsService);

        StepVerifier.create(service.streamChat("session", userId, "hello"))
            .expectNext("Hello ")
            .expectNext("World")
            .verifyComplete();

        ArgumentCaptor<ChatCacheEntry> captor = ArgumentCaptor.forClass(ChatCacheEntry.class);
        verify(cacheService).put(eq(CacheNames.CHAT), anyString(), captor.capture(), any());
        assertThat(captor.getValue().response()).isEqualTo("Hello World");
    }
}

package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import com.advansys.legal_ai_assistant.cache.CacheNames;
import com.advansys.legal_ai_assistant.cache.CacheKeyGenerator;
import com.advansys.legal_ai_assistant.cache.CacheInvalidationService;
import com.advansys.legal_ai_assistant.cache.DistributedLockService;
import com.advansys.legal_ai_assistant.cache.RedisCacheService;
import com.advansys.legal_ai_assistant.cache.model.AnalysisCacheEntry;
import com.advansys.legal_ai_assistant.cache.model.ChatCacheEntry;
import com.advansys.legal_ai_assistant.cache.model.DocumentMetadataCacheEntry;
import com.advansys.legal_ai_assistant.cache.model.EmbeddingCacheEntry;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisResult;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthComponent;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.SystemHealth;
import org.springframework.boot.actuate.health.SystemHealth;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
    "spring.ai.openai.api-key=test-key-for-cache",
    "spring.ai.anthropic.api-key=test-key-for-cache",
    "spring.ai.google.genai.api-key=test-key-for-cache"
})
class CacheIntegrationTest {

    @DynamicPropertySource
    static void registerRedisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", TestcontainersConfiguration::redisHost);
        registry.add("spring.data.redis.port", TestcontainersConfiguration::redisPort);
    }

    @Autowired
    private RedisCacheService cacheService;

    @Autowired
    private DistributedLockService lockService;

    @Autowired
    private CacheKeyGenerator cacheKeyGenerator;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private HealthEndpoint healthEndpoint;

    @Test
    void shouldStoreAndRetrieveChatCacheEntry() {
        ChatCacheEntry entry = new ChatCacheEntry(
            "hash",
            "hello",
            "cached",
            "GENERAL_LEGAL",
            0,
            Instant.now(),
            1L
        );

        cacheService.put(CacheNames.CHAT, "integration-key", entry, Duration.ofMinutes(5));

        var result = cacheService.get(CacheNames.CHAT, "integration-key", ChatCacheEntry.class);
        assertThat(result).isPresent();
        assertThat(result.get().response()).isEqualTo("cached");
    }

    @Test
    void shouldPreventConcurrentLockAcquisition() {
        String lockKey = cacheKeyGenerator.generate(CacheNames.LOCK, "query", "stampede");

        Optional<String> first = lockService.tryLock(lockKey, Duration.ofSeconds(5));
        Optional<String> second = lockService.tryLock(lockKey, Duration.ofSeconds(5));

        assertThat(first).isPresent();
        assertThat(second).isEmpty();

        lockService.unlock(lockKey, first.orElseThrow());
    }

    @Test
    void shouldInvalidateDocumentCaches() {
        String documentId = "doc-123";

        cacheService.put(CacheNames.ANALYSIS, documentId + ":FULL",
            new AnalysisCacheEntry(documentId, "FULL", Instant.now(), new AnalysisResult(java.util.List.of(), null, null, null), 10L),
            Duration.ofMinutes(5));
        cacheService.put(CacheNames.EMBEDDING, documentId + ":0",
            new EmbeddingCacheEntry(documentId, 0, "text", new float[] {1.0f}, "default", Instant.now()),
            Duration.ofMinutes(5));
        cacheService.put(CacheNames.DOCUMENT, documentId + ":metadata",
            new DocumentMetadataCacheEntry(documentId, "file.pdf", "application/pdf", 10L, null, Instant.now(), "user", "session", 10, 1),
            Duration.ofMinutes(5));

        cacheInvalidationService.invalidateDocumentCaches(documentId);

        assertThat(cacheService.get(CacheNames.ANALYSIS, documentId + ":FULL", AnalysisCacheEntry.class)).isEmpty();
        assertThat(cacheService.get(CacheNames.EMBEDDING, documentId + ":0", EmbeddingCacheEntry.class)).isEmpty();
        assertThat(cacheService.get(CacheNames.DOCUMENT, documentId + ":metadata", DocumentMetadataCacheEntry.class)).isEmpty();
    }

    @Test
    void healthEndpointShouldReportRedis() {
        HealthComponent health = healthEndpoint.health();
        if (health instanceof SystemHealth systemHealth) {
            assertThat(systemHealth.getStatus().getCode()).isEqualTo("UP");
            assertThat(systemHealth.getComponents()).containsKey("redis");
            return;
        }
        if (health instanceof Health resolved) {
            assertThat(resolved.getStatus().getCode()).isEqualTo("UP");
            assertThat(resolved.getDetails()).containsKey("redis");
            return;
        }
        fail("Unexpected health component type: " + health.getClass().getName());
    }
}

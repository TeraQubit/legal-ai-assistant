package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.agent.AgentResponse;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.cache.model.QueryCacheEntry;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.advansys.legal_ai_assistant.metrics.LlmMetricsService;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

@Service
public class CachedAgentService {

    private static final Logger log = LoggerFactory.getLogger(CachedAgentService.class);
    private static final Duration QUERY_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);
    private static final int LOCK_WAIT_RETRIES = 5;
    private static final long LOCK_WAIT_MS = 100L;

    private final RedisCacheService cacheService;
    private final DistributedLockService lockService;
    private final CacheKeyGenerator cacheKeyGenerator;
    private final LlmMetricsService llmMetricsService;

    public CachedAgentService(RedisCacheService cacheService,
                              DistributedLockService lockService,
                              CacheKeyGenerator cacheKeyGenerator,
                              LlmMetricsService llmMetricsService) {
        this.cacheService = cacheService;
        this.lockService = lockService;
        this.cacheKeyGenerator = cacheKeyGenerator;
        this.llmMetricsService = llmMetricsService;
    }

    public AgentResponse getOrCompute(String userInput, Supplier<AgentResponse> supplier) {
        String normalized = normalize(userInput);
        String queryHash = sha256(normalized);
        String cacheKey = queryHash;

        Optional<QueryCacheEntry> cached = cacheService.get(CacheNames.QUERY, cacheKey, QueryCacheEntry.class);
        if (cached.isPresent()) {
            llmMetricsService.recordCacheHit("agent");
            QueryCacheEntry entry = cached.get();
            AgentType agentType = parseAgentType(entry.category());
            QueryCacheEntry updated = new QueryCacheEntry(
                entry.queryHash(),
                entry.normalizedQuery(),
                entry.response(),
                entry.category(),
                entry.cachedAt(),
                entry.hitCount() + 1,
                Instant.now()
            );
            cacheService.put(CacheNames.QUERY, cacheKey, updated, QUERY_TTL);
            return AgentResponse.success(entry.response(), agentType);
        }

        llmMetricsService.recordCacheMiss("agent");

        String lockKey = cacheKeyGenerator.generate(CacheNames.LOCK, "query", cacheKey);
        Optional<String> lockId = lockService.tryLock(lockKey, LOCK_TTL);
        if (lockId.isPresent()) {
            Timer.Sample sample = llmMetricsService.startTimer();
            try {
                AgentResponse response = supplier.get();
                cacheResponseIfSuccessful(cacheKey, normalized, response);
                boolean error = response == null || !response.success();
                llmMetricsService.recordCall("unknown", "agent", sample, error, error ? "response_error" : null);
                return response;
            } catch (Exception ex) {
                llmMetricsService.recordCall("unknown", "agent", sample, true, ex.getClass().getSimpleName());
                throw ex;
            } finally {
                lockService.unlock(lockKey, lockId.get());
            }
        }

        for (int attempt = 0; attempt < LOCK_WAIT_RETRIES; attempt++) {
            sleep(LOCK_WAIT_MS);
            Optional<QueryCacheEntry> retry = cacheService.get(CacheNames.QUERY, cacheKey, QueryCacheEntry.class);
            if (retry.isPresent()) {
                QueryCacheEntry entry = retry.get();
                llmMetricsService.recordCacheHit("agent");
                return AgentResponse.success(entry.response(), parseAgentType(entry.category()));
            }
        }

        log.debug("Lock not acquired for {}. Falling back to direct computation.", cacheKey);
        Timer.Sample sample = llmMetricsService.startTimer();
        try {
            AgentResponse response = supplier.get();
            cacheResponseIfSuccessful(cacheKey, normalized, response);
            boolean error = response == null || !response.success();
            llmMetricsService.recordCall("unknown", "agent", sample, error, error ? "response_error" : null);
            return response;
        } catch (Exception ex) {
            llmMetricsService.recordCall("unknown", "agent", sample, true, ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private void cacheResponseIfSuccessful(String cacheKey, String normalizedQuery, AgentResponse response) {
        if (response == null || !response.success() || response.content() == null) {
            return;
        }
        QueryCacheEntry entry = new QueryCacheEntry(
            cacheKey,
            normalizedQuery,
            response.content(),
            response.agentType().name(),
            Instant.now(),
            1L,
            Instant.now()
        );
        cacheService.put(CacheNames.QUERY, cacheKey, entry, QUERY_TTL);
    }

    private String normalize(String input) {
        return input == null ? "" : input.trim().toLowerCase();
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    private AgentType parseAgentType(String value) {
        try {
            return value == null ? AgentType.GENERAL_LEGAL : AgentType.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return AgentType.GENERAL_LEGAL;
        }
    }

    private void sleep(long durationMs) {
        try {
            Thread.sleep(durationMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}

package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.ChatCacheEntry;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.service.AgentOrchestratorService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import com.advansys.legal_ai_assistant.metrics.LlmMetricsService;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
public class CachedChatService {

    private static final Logger log = LoggerFactory.getLogger(CachedChatService.class);
    private static final Duration CHAT_TTL = Duration.ofHours(24);

    private final AgentOrchestratorService orchestratorService;
    private final RedisCacheService cacheService;
    private final LlmMetricsService llmMetricsService;

    public CachedChatService(AgentOrchestratorService orchestratorService,
                             RedisCacheService cacheService,
                             LlmMetricsService llmMetricsService) {
        this.orchestratorService = orchestratorService;
        this.cacheService = cacheService;
        this.llmMetricsService = llmMetricsService;
    }

    public Flux<String> streamChat(String sessionId, UUID userId, String message) {
        boolean clearCorrelationId = ensureCorrelationId();
        applyMdcContext(sessionId, userId == null ? null : userId.toString());

        String normalized = normalize(message);
        String messageHash = sha256(userId + ":" + sessionId + ":" + normalized);
        String cacheKey = userId + ":" + sessionId + ":" + messageHash;

        Optional<ChatCacheEntry> cached = cacheService.get(CacheNames.CHAT, cacheKey, ChatCacheEntry.class);
        if (cached.isPresent()) {
            log.debug("Cache hit for chat message {}", cacheKey);
            llmMetricsService.recordCacheHit("chat");
            return Flux.just(cached.get().response());
        }

        llmMetricsService.recordCacheMiss("chat");

        Timer.Sample sample = llmMetricsService.startTimer();
        AtomicBoolean recorded = new AtomicBoolean(false);
        StringBuilder responseBuilder = new StringBuilder();
        return orchestratorService.streamRequest(sessionId, userId, message)
            .doOnNext(chunk -> {
                if (chunk != null) {
                    responseBuilder.append(chunk);
                }
            })
            .doOnComplete(() -> {
                String response = responseBuilder.toString();
                if (!response.isBlank()) {
                    ChatCacheEntry entry = new ChatCacheEntry(
                        messageHash,
                        message,
                        response,
                        orchestratorService.getRouteForQuery(message).name(),
                        0,
                        Instant.now(),
                        1L
                    );
                    cacheService.put(CacheNames.CHAT, cacheKey, entry, CHAT_TTL);
                    log.debug("Cached chat response for key {}", cacheKey);
                }
                if (recorded.compareAndSet(false, true)) {
                    llmMetricsService.recordCall("unknown", "chat", sample, false, null);
                }
            })
            .doOnError(error -> {
                if (recorded.compareAndSet(false, true)) {
                    llmMetricsService.recordCall("unknown", "chat", sample, true, error.getClass().getSimpleName());
                }
            })
            .doFinally(signal -> clearMdcContext(clearCorrelationId));
    }

    public Flux<String> streamChat(String sessionId, UUID userId, String message, LanguageCode outputLanguage) {
        if (outputLanguage == null) {
            return streamChat(sessionId, userId, message);
        }

        boolean clearCorrelationId = ensureCorrelationId();
        applyMdcContext(sessionId, userId == null ? null : userId.toString());

        String normalized = normalize(message);
        String messageHash = sha256(userId + ":" + sessionId + ":" + normalized + ":" + outputLanguage.name());
        String cacheKey = userId + ":" + sessionId + ":" + messageHash;

        Optional<ChatCacheEntry> cached = cacheService.get(CacheNames.CHAT, cacheKey, ChatCacheEntry.class);
        if (cached.isPresent()) {
            log.debug("Cache hit for bilingual chat message {}", cacheKey);
            llmMetricsService.recordCacheHit("chat");
            return Flux.just(cached.get().response());
        }

        llmMetricsService.recordCacheMiss("chat");

        Timer.Sample sample = llmMetricsService.startTimer();
        AtomicBoolean recorded = new AtomicBoolean(false);
        StringBuilder responseBuilder = new StringBuilder();
        return orchestratorService.streamRequest(sessionId, userId, message, outputLanguage)
            .doOnNext(chunk -> {
                if (chunk != null) responseBuilder.append(chunk);
            })
            .doOnComplete(() -> {
                String response = responseBuilder.toString();
                if (!response.isBlank()) {
                    ChatCacheEntry entry = new ChatCacheEntry(
                        messageHash, message, response,
                        orchestratorService.getRouteForQuery(message).name(),
                        0, Instant.now(), 1L
                    );
                    cacheService.put(CacheNames.CHAT, cacheKey, entry, CHAT_TTL);
                }
                if (recorded.compareAndSet(false, true)) {
                    llmMetricsService.recordCall("unknown", "chat", sample, false, null);
                }
            })
            .doOnError(error -> {
                if (recorded.compareAndSet(false, true)) {
                    llmMetricsService.recordCall("unknown", "chat", sample, true, error.getClass().getSimpleName());
                }
            })
            .doFinally(signal -> clearMdcContext(clearCorrelationId));
    }

    private String normalize(String message) {
        return message == null ? "" : message.trim().toLowerCase();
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

    private boolean ensureCorrelationId() {
        if (MDC.get("correlationId") == null) {
            MDC.put("correlationId", UUID.randomUUID().toString());
            return true;
        }
        return false;
    }

    private void applyMdcContext(String sessionId, String userId) {
        if (userId != null) {
            MDC.put("userId", userId);
        }
        if (sessionId != null) {
            MDC.put("sessionId", sessionId);
        }
    }

    private void clearMdcContext(boolean clearCorrelationId) {
        MDC.remove("userId");
        MDC.remove("sessionId");
        if (clearCorrelationId) {
            MDC.remove("correlationId");
        }
    }
}

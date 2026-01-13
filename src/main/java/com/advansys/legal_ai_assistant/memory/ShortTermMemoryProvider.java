package com.advansys.legal_ai_assistant.memory;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import com.advansys.legal_ai_assistant.repository.ChatMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-term memory provider managing working memory window.
 * Maintains recent conversation context within token limits.
 */
@Component
public class ShortTermMemoryProvider implements MemoryProvider {

    private static final Logger log = LoggerFactory.getLogger(ShortTermMemoryProvider.class);

    private final ChatMessageRepository chatMessageRepository;
    private final MemoryConfig config;

    // Cache of recent messages per session to avoid repeated DB calls
    private final ConcurrentHashMap<String, List<MemoryContext>> recentContextCache = new ConcurrentHashMap<>();

    public ShortTermMemoryProvider(ChatMessageRepository chatMessageRepository, MemoryConfig config) {
        this.chatMessageRepository = chatMessageRepository;
        this.config = config;
    }

    @Override
    public MemoryType getMemoryType() {
        return MemoryType.SHORT_TERM;
    }

    @Override
    public List<MemoryContext> retrieve(String sessionId, String query, int maxTokens) {
        log.debug("Retrieving short-term memory for session '{}', maxTokens: {}", sessionId, maxTokens);

        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);

        if (messages.isEmpty()) {
            return Collections.emptyList();
        }

        // Get the most recent messages within the window size
        int windowSize = config.getWorkingMemoryWindowSize();
        int startIndex = Math.max(0, messages.size() - windowSize);
        List<ChatMessage> recentMessages = messages.subList(startIndex, messages.size());

        List<MemoryContext> contexts = new ArrayList<>();
        int tokenCount = 0;

        // Convert to MemoryContext, respecting token budget
        for (int i = 0; i < recentMessages.size() && tokenCount < maxTokens; i++) {
            ChatMessage msg = recentMessages.get(i);
            MemoryContext ctx = MemoryContext.builder()
                .id("short-term-" + msg.getId())
                .type(MemoryType.SHORT_TERM)
                .content(formatMessage(msg))
                .relevanceScore(calculateRecency(i, recentMessages.size()))
                .priority(1)
                .timestamp(msg.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant())
                .metadata("message_type", msg.getMessageType())
                .metadata("message_index", i)
                .build();

            if (tokenCount + ctx.getEstimatedTokens() <= maxTokens) {
                contexts.add(ctx);
                tokenCount += ctx.getEstimatedTokens();
            }
        }

        log.debug("Retrieved {} recent messages ({} tokens) for session '{}'",
            contexts.size(), tokenCount, sessionId);

        return contexts;
    }

    @Override
    public void store(String sessionId, MemoryContext context) {
        // Short-term memory is stored via PostgresChatMemory
        // This is mainly for caching purposes
        recentContextCache.computeIfAbsent(sessionId, k -> new ArrayList<>()).add(context);

        // Keep cache bounded
        List<MemoryContext> cached = recentContextCache.get(sessionId);
        if (cached.size() > config.getWorkingMemoryWindowSize() * 2) {
            cached.subList(0, cached.size() - config.getWorkingMemoryWindowSize()).clear();
        }
    }

    @Override
    public void clear(String sessionId) {
        recentContextCache.remove(sessionId);
        log.debug("Cleared short-term memory cache for session '{}'", sessionId);
    }

    @Override
    public int getTokenUsage(String sessionId) {
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        int windowSize = config.getWorkingMemoryWindowSize();
        int startIndex = Math.max(0, messages.size() - windowSize);

        return messages.subList(startIndex, messages.size()).stream()
            .mapToInt(m -> estimateTokens(m.getContent()))
            .sum();
    }

    @Override
    public boolean hasContent(String sessionId) {
        return chatMessageRepository.existsBySessionId(sessionId);
    }

    /**
     * Gets the working memory window - the N most recent messages.
     */
    public List<ChatMessage> getWorkingMemoryWindow(String sessionId) {
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        int windowSize = config.getWorkingMemoryWindowSize();
        int startIndex = Math.max(0, messages.size() - windowSize);
        return messages.subList(startIndex, messages.size());
    }

    /**
     * Gets the count of messages in working memory.
     */
    public int getWorkingMemoryCount(String sessionId) {
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        return Math.min(messages.size(), config.getWorkingMemoryWindowSize());
    }

    /**
     * Gets total message count for a session (used for summarization decisions).
     */
    public int getTotalMessageCount(String sessionId) {
        return (int) chatMessageRepository.countBySessionId(sessionId);
    }

    private String formatMessage(ChatMessage msg) {
        String role = msg.getMessageType().equals("USER") ? "User" : "Assistant";
        return role + ": " + msg.getContent();
    }

    private double calculateRecency(int index, int total) {
        // More recent messages get higher scores
        return 0.5 + 0.5 * ((double) index / total);
    }

    private int estimateTokens(String text) {
        return text != null ? text.length() / 4 : 0;
    }
}

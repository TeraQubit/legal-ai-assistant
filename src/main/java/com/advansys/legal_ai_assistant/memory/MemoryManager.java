package com.advansys.legal_ai_assistant.memory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Central manager for all memory types.
 * Orchestrates retrieval from different memory providers and manages token budgets.
 */
@Service
public class MemoryManager {

    private static final Logger log = LoggerFactory.getLogger(MemoryManager.class);

    private final MemoryConfig config;
    private final Map<MemoryType, MemoryProvider> providers;

    public MemoryManager(MemoryConfig config, List<MemoryProvider> providerList) {
        this.config = config;
        this.providers = providerList.stream()
            .collect(Collectors.toMap(MemoryProvider::getMemoryType, p -> p));

        log.info("MemoryManager initialized with {} providers: {}",
            providers.size(),
            providers.keySet().stream().map(MemoryType::getDisplayName).collect(Collectors.joining(", ")));
    }

    /**
     * Retrieves unified context from all memory types for a query.
     * Manages token budget allocation across memory types.
     *
     * @param sessionId The session identifier
     * @param query The user query
     * @param conversationHistory Current conversation messages
     * @return Combined context ready for LLM injection
     */
    public UnifiedContext getUnifiedContext(String sessionId, String query, List<Message> conversationHistory) {
        log.debug("Building unified context for session '{}', query: '{}'",
            sessionId, truncate(query, 50));

        UnifiedContext.Builder contextBuilder = UnifiedContext.builder()
            .sessionId(sessionId)
            .query(query);

        int remainingTokens = config.getMaxContextTokens();
        List<MemoryContext> allContexts = new ArrayList<>();

        // 1. Session Document Memory (highest priority when user has uploaded docs)
        MemoryProvider sessionDocProvider = providers.get(MemoryType.SESSION_DOCUMENT);
        if (sessionDocProvider != null && sessionDocProvider.hasContent(sessionId)) {
            int budget = Math.min(config.getSessionDocumentTokenBudget(), remainingTokens);
            List<MemoryContext> sessionDocs = sessionDocProvider.retrieve(sessionId, query, budget);
            if (!sessionDocs.isEmpty()) {
                allContexts.addAll(sessionDocs);
                int usedTokens = sessionDocs.stream().mapToInt(MemoryContext::getEstimatedTokens).sum();
                remainingTokens -= usedTokens;
                log.debug("Session documents: {} contexts, {} tokens", sessionDocs.size(), usedTokens);
            }
        }

        // 2. Short-term Memory (recent conversation window)
        MemoryProvider shortTermProvider = providers.get(MemoryType.SHORT_TERM);
        if (shortTermProvider != null) {
            int budget = Math.min(config.getShortTermTokenBudget(), remainingTokens);
            List<MemoryContext> shortTerm = shortTermProvider.retrieve(sessionId, query, budget);
            if (!shortTerm.isEmpty()) {
                allContexts.addAll(shortTerm);
                int usedTokens = shortTerm.stream().mapToInt(MemoryContext::getEstimatedTokens).sum();
                remainingTokens -= usedTokens;
                log.debug("Short-term memory: {} contexts, {} tokens", shortTerm.size(), usedTokens);
            }
        }

        // 3. Episodic Memory (conversation summaries)
        MemoryProvider episodicProvider = providers.get(MemoryType.EPISODIC);
        if (episodicProvider != null && episodicProvider.hasContent(sessionId)) {
            int budget = Math.min(config.getEpisodicTokenBudget(), remainingTokens);
            List<MemoryContext> episodic = episodicProvider.retrieve(sessionId, query, budget);
            if (!episodic.isEmpty()) {
                allContexts.addAll(episodic);
                int usedTokens = episodic.stream().mapToInt(MemoryContext::getEstimatedTokens).sum();
                remainingTokens -= usedTokens;
                log.debug("Episodic memory: {} contexts, {} tokens", episodic.size(), usedTokens);
            }
        }

        // 4. Long-term Memory (knowledge base)
        MemoryProvider longTermProvider = providers.get(MemoryType.LONG_TERM);
        if (longTermProvider != null) {
            int budget = Math.min(config.getLongTermTokenBudget(), remainingTokens);
            List<MemoryContext> longTerm = longTermProvider.retrieve(sessionId, query, budget);
            if (!longTerm.isEmpty()) {
                allContexts.addAll(longTerm);
                int usedTokens = longTerm.stream().mapToInt(MemoryContext::getEstimatedTokens).sum();
                log.debug("Long-term memory: {} contexts, {} tokens", longTerm.size(), usedTokens);
            }
        }

        // Sort all contexts by effective score
        allContexts.sort((a, b) -> Double.compare(b.getEffectiveScore(), a.getEffectiveScore()));

        contextBuilder.contexts(allContexts);
        contextBuilder.totalTokensUsed(config.getMaxContextTokens() - remainingTokens);

        UnifiedContext unifiedContext = contextBuilder.build();
        log.info("Unified context built: {} total contexts, {} tokens used",
            allContexts.size(), unifiedContext.getTotalTokensUsed());

        return unifiedContext;
    }

    /**
     * Builds system messages from unified context for LLM injection.
     *
     * @param unifiedContext The unified context
     * @return List of system messages to inject
     */
    public List<Message> buildContextMessages(UnifiedContext unifiedContext) {
        List<Message> messages = new ArrayList<>();

        // Group contexts by type for organized presentation
        Map<MemoryType, List<MemoryContext>> byType = unifiedContext.getContexts().stream()
            .collect(Collectors.groupingBy(MemoryContext::getType));

        // Session Documents (highest priority - show first)
        List<MemoryContext> sessionDocs = byType.get(MemoryType.SESSION_DOCUMENT);
        if (sessionDocs != null && !sessionDocs.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("=== USER UPLOADED DOCUMENTS ===\n\n");
            sb.append("The user has uploaded the following documents for this conversation. ");
            sb.append("Use this information to answer their questions:\n\n");

            for (MemoryContext ctx : sessionDocs) {
                String fileName = (String) ctx.getMetadata("file_name");
                if (fileName != null) {
                    sb.append("--- From: ").append(fileName).append(" ---\n");
                }
                sb.append(ctx.getContent()).append("\n\n");
            }
            sb.append("=== END UPLOADED DOCUMENTS ===\n");

            messages.add(new SystemMessage(sb.toString()));
        }

        // Episodic Memory (conversation summaries)
        List<MemoryContext> episodic = byType.get(MemoryType.EPISODIC);
        if (episodic != null && !episodic.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("=== CONVERSATION HISTORY SUMMARY ===\n\n");
            for (MemoryContext ctx : episodic) {
                sb.append(ctx.getContent()).append("\n");
            }
            sb.append("\n=== END SUMMARY ===\n");
            messages.add(new SystemMessage(sb.toString()));
        }

        // Long-term Memory (knowledge base)
        List<MemoryContext> longTerm = byType.get(MemoryType.LONG_TERM);
        if (longTerm != null && !longTerm.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("=== RELEVANT LEGAL KNOWLEDGE ===\n\n");
            for (MemoryContext ctx : longTerm) {
                sb.append(ctx.getContent()).append("\n\n");
            }
            sb.append("=== END LEGAL KNOWLEDGE ===\n");
            messages.add(new SystemMessage(sb.toString()));
        }

        return messages;
    }

    /**
     * Stores context in the appropriate memory provider.
     */
    public void store(String sessionId, MemoryContext context) {
        MemoryProvider provider = providers.get(context.getType());
        if (provider != null) {
            provider.store(sessionId, context);
        }
    }

    /**
     * Clears all memory for a session.
     */
    public void clearSession(String sessionId) {
        log.info("Clearing all memory for session '{}'", sessionId);
        for (MemoryProvider provider : providers.values()) {
            provider.clear(sessionId);
        }
    }

    /**
     * Gets the memory configuration.
     */
    public MemoryConfig getConfig() {
        return config;
    }

    /**
     * Checks if any memory provider has content for the session.
     */
    public boolean hasAnyContent(String sessionId) {
        return providers.values().stream()
            .anyMatch(p -> p.hasContent(sessionId));
    }

    /**
     * Gets a specific memory provider by type.
     */
    public Optional<MemoryProvider> getProvider(MemoryType type) {
        return Optional.ofNullable(providers.get(type));
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}

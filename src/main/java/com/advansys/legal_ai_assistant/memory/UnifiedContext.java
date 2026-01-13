package com.advansys.legal_ai_assistant.memory;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Represents the unified context assembled from all memory types.
 * Contains prioritized context ready for LLM injection.
 */
public class UnifiedContext {
    private final String sessionId;
    private final String query;
    private final List<MemoryContext> contexts;
    private final int totalTokensUsed;

    private UnifiedContext(Builder builder) {
        this.sessionId = builder.sessionId;
        this.query = builder.query;
        this.contexts = new ArrayList<>(builder.contexts);
        this.totalTokensUsed = builder.totalTokensUsed;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getQuery() {
        return query;
    }

    public List<MemoryContext> getContexts() {
        return new ArrayList<>(contexts);
    }

    public int getTotalTokensUsed() {
        return totalTokensUsed;
    }

    /**
     * Gets contexts of a specific type.
     */
    public List<MemoryContext> getContextsByType(MemoryType type) {
        return contexts.stream()
            .filter(c -> c.getType() == type)
            .collect(Collectors.toList());
    }

    /**
     * Checks if context has any session documents.
     */
    public boolean hasSessionDocuments() {
        return contexts.stream()
            .anyMatch(c -> c.getType() == MemoryType.SESSION_DOCUMENT);
    }

    /**
     * Checks if context has episodic memory (summaries).
     */
    public boolean hasEpisodicMemory() {
        return contexts.stream()
            .anyMatch(c -> c.getType() == MemoryType.EPISODIC);
    }

    /**
     * Checks if context has long-term memory.
     */
    public boolean hasLongTermMemory() {
        return contexts.stream()
            .anyMatch(c -> c.getType() == MemoryType.LONG_TERM);
    }

    /**
     * Gets the highest scoring context.
     */
    public MemoryContext getTopContext() {
        return contexts.isEmpty() ? null : contexts.get(0);
    }

    /**
     * Checks if the context is empty.
     */
    public boolean isEmpty() {
        return contexts.isEmpty();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String sessionId;
        private String query;
        private List<MemoryContext> contexts = new ArrayList<>();
        private int totalTokensUsed = 0;

        public Builder sessionId(String sessionId) {
            this.sessionId = sessionId;
            return this;
        }

        public Builder query(String query) {
            this.query = query;
            return this;
        }

        public Builder contexts(List<MemoryContext> contexts) {
            this.contexts = new ArrayList<>(contexts);
            return this;
        }

        public Builder addContext(MemoryContext context) {
            this.contexts.add(context);
            return this;
        }

        public Builder totalTokensUsed(int totalTokensUsed) {
            this.totalTokensUsed = totalTokensUsed;
            return this;
        }

        public UnifiedContext build() {
            return new UnifiedContext(this);
        }
    }

    @Override
    public String toString() {
        return "UnifiedContext{" +
            "sessionId='" + sessionId + '\'' +
            ", contextCount=" + contexts.size() +
            ", tokensUsed=" + totalTokensUsed +
            '}';
    }
}

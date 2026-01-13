package com.advansys.legal_ai_assistant.memory;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a piece of context from any memory type.
 * Used for unified context management and prioritization.
 */
public class MemoryContext {
    private final String id;
    private final MemoryType type;
    private final String content;
    private final double relevanceScore;
    private final int priority;
    private final int estimatedTokens;
    private final Instant timestamp;
    private final Map<String, Object> metadata;

    private MemoryContext(Builder builder) {
        this.id = builder.id;
        this.type = builder.type;
        this.content = builder.content;
        this.relevanceScore = builder.relevanceScore;
        this.priority = builder.priority;
        this.estimatedTokens = builder.estimatedTokens;
        this.timestamp = builder.timestamp;
        this.metadata = new HashMap<>(builder.metadata);
    }

    public String getId() {
        return id;
    }

    public MemoryType getType() {
        return type;
    }

    public String getContent() {
        return content;
    }

    public double getRelevanceScore() {
        return relevanceScore;
    }

    public int getPriority() {
        return priority;
    }

    public int getEstimatedTokens() {
        return estimatedTokens;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public Map<String, Object> getMetadata() {
        return new HashMap<>(metadata);
    }

    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * Calculates the effective score for context prioritization.
     * Combines relevance and priority with time decay.
     */
    public double getEffectiveScore() {
        // Higher priority = lower number = higher score contribution
        double priorityBoost = 1.0 + (0.2 * (4 - priority));

        // Time decay - more recent context gets slight boost
        long ageSeconds = Instant.now().getEpochSecond() - timestamp.getEpochSecond();
        double timeDecay = Math.max(0.5, 1.0 - (ageSeconds / 3600.0) * 0.1); // 10% decay per hour

        return relevanceScore * priorityBoost * timeDecay;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private MemoryType type;
        private String content;
        private double relevanceScore = 1.0;
        private int priority = 2;
        private int estimatedTokens = 0;
        private Instant timestamp = Instant.now();
        private Map<String, Object> metadata = new HashMap<>();

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder type(MemoryType type) {
            this.type = type;
            this.priority = type.getDefaultPriority();
            return this;
        }

        public Builder content(String content) {
            this.content = content;
            // Rough token estimation (4 chars per token average)
            this.estimatedTokens = content != null ? content.length() / 4 : 0;
            return this;
        }

        public Builder relevanceScore(double relevanceScore) {
            this.relevanceScore = relevanceScore;
            return this;
        }

        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        public Builder estimatedTokens(int estimatedTokens) {
            this.estimatedTokens = estimatedTokens;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder metadata(String key, Object value) {
            this.metadata.put(key, value);
            return this;
        }

        public Builder metadata(Map<String, Object> metadata) {
            this.metadata.putAll(metadata);
            return this;
        }

        public MemoryContext build() {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(type, "type must not be null");
            Objects.requireNonNull(content, "content must not be null");
            return new MemoryContext(this);
        }
    }

    @Override
    public String toString() {
        return "MemoryContext{" +
            "id='" + id + '\'' +
            ", type=" + type +
            ", relevanceScore=" + relevanceScore +
            ", priority=" + priority +
            ", tokens=" + estimatedTokens +
            '}';
    }
}

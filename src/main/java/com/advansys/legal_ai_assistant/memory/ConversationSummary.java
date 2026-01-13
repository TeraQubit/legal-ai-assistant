package com.advansys.legal_ai_assistant.memory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a summary of a conversation segment for episodic memory.
 */
public class ConversationSummary {
    private final String id;
    private final String sessionId;
    private final String summary;
    private final List<String> keyTopics;
    private final List<String> referencedDocuments;
    private final int messageCount;
    private final int startMessageIndex;
    private final int endMessageIndex;
    private final Instant createdAt;

    public ConversationSummary(
            String id,
            String sessionId,
            String summary,
            List<String> keyTopics,
            List<String> referencedDocuments,
            int messageCount,
            int startMessageIndex,
            int endMessageIndex) {
        this.id = id;
        this.sessionId = sessionId;
        this.summary = summary;
        this.keyTopics = new ArrayList<>(keyTopics);
        this.referencedDocuments = new ArrayList<>(referencedDocuments);
        this.messageCount = messageCount;
        this.startMessageIndex = startMessageIndex;
        this.endMessageIndex = endMessageIndex;
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getSummary() {
        return summary;
    }

    public List<String> getKeyTopics() {
        return new ArrayList<>(keyTopics);
    }

    public List<String> getReferencedDocuments() {
        return new ArrayList<>(referencedDocuments);
    }

    public int getMessageCount() {
        return messageCount;
    }

    public int getStartMessageIndex() {
        return startMessageIndex;
    }

    public int getEndMessageIndex() {
        return endMessageIndex;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Converts this summary to a MemoryContext for unified handling.
     */
    public MemoryContext toMemoryContext() {
        StringBuilder content = new StringBuilder();
        content.append("=== CONVERSATION SUMMARY ===\n");
        content.append(summary).append("\n\n");

        if (!keyTopics.isEmpty()) {
            content.append("Key Topics: ").append(String.join(", ", keyTopics)).append("\n");
        }
        if (!referencedDocuments.isEmpty()) {
            content.append("Documents Referenced: ").append(String.join(", ", referencedDocuments)).append("\n");
        }
        content.append("=== END SUMMARY ===");

        return MemoryContext.builder()
            .id(id)
            .type(MemoryType.EPISODIC)
            .content(content.toString())
            .relevanceScore(0.8) // Summaries have high baseline relevance
            .timestamp(createdAt)
            .metadata("message_count", messageCount)
            .metadata("start_index", startMessageIndex)
            .metadata("end_index", endMessageIndex)
            .build();
    }
}

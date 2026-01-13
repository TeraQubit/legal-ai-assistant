package com.advansys.legal_ai_assistant.memory;

import com.advansys.legal_ai_assistant.service.EmbeddingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;

/**
 * Long-term memory provider for persistent knowledge base.
 * Wraps the existing RAG system to provide legal knowledge context.
 */
@Component
public class LongTermMemoryProvider implements MemoryProvider {

    private static final Logger log = LoggerFactory.getLogger(LongTermMemoryProvider.class);

    private final EmbeddingService embeddingService;
    private final MemoryConfig config;

    public LongTermMemoryProvider(EmbeddingService embeddingService, MemoryConfig config) {
        this.embeddingService = embeddingService;
        this.config = config;
    }

    @Override
    public MemoryType getMemoryType() {
        return MemoryType.LONG_TERM;
    }

    @Override
    public List<MemoryContext> retrieve(String sessionId, String query, int maxTokens) {
        log.debug("Retrieving long-term memory for query: '{}', maxTokens: {}",
            truncate(query, 50), maxTokens);

        try {
            // Use a lower threshold for long-term memory to get more context
            double threshold = 0.5;
            int topK = 5;

            List<Document> documents = embeddingService.searchSimilar(query, topK, threshold);

            if (documents.isEmpty()) {
                log.debug("No relevant long-term knowledge found");
                return Collections.emptyList();
            }

            List<MemoryContext> contexts = new ArrayList<>();
            int tokenCount = 0;

            for (int i = 0; i < documents.size(); i++) {
                Document doc = documents.get(i);
                int docTokens = estimateTokens(doc.getText());

                if (tokenCount + docTokens > maxTokens) {
                    break;
                }

                Map<String, Object> metadata = doc.getMetadata();

                // Calculate relevance score (documents are already sorted by similarity)
                double relevance = 1.0 - (0.1 * i); // Slight decay for ranking

                MemoryContext ctx = MemoryContext.builder()
                    .id("long-term-" + UUID.randomUUID().toString().substring(0, 8))
                    .type(MemoryType.LONG_TERM)
                    .content(formatDocumentContent(doc))
                    .relevanceScore(relevance)
                    .priority(3) // Lower priority than session docs
                    .timestamp(Instant.now())
                    .metadata("title", metadata.getOrDefault("title", "Unknown"))
                    .metadata("document_type", metadata.getOrDefault("document_type", "Legal Document"))
                    .metadata("source", metadata.getOrDefault("source", "Knowledge Base"))
                    .build();

                contexts.add(ctx);
                tokenCount += ctx.getEstimatedTokens();
            }

            log.debug("Retrieved {} long-term memory contexts ({} tokens)",
                contexts.size(), tokenCount);

            return contexts;
        } catch (Exception e) {
            log.error("Error retrieving long-term memory: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public void store(String sessionId, MemoryContext context) {
        // Long-term memory is managed by DocumentIngestionService
        log.debug("Direct store not supported for long-term memory - use DocumentIngestionService");
    }

    @Override
    public void clear(String sessionId) {
        // Long-term memory is global, not session-specific
        log.debug("Clear not applicable for long-term memory");
    }

    @Override
    public int getTokenUsage(String sessionId) {
        // Long-term memory usage is query-dependent, return 0
        return 0;
    }

    @Override
    public boolean hasContent(String sessionId) {
        // Long-term memory is always available if documents exist
        // This is a simplified check - actual availability depends on query relevance
        return true;
    }

    /**
     * Formats document content for context injection.
     */
    private String formatDocumentContent(Document doc) {
        Map<String, Object> metadata = doc.getMetadata();
        StringBuilder sb = new StringBuilder();

        String title = (String) metadata.getOrDefault("title", "Unknown Document");
        String type = (String) metadata.getOrDefault("document_type", "Legal Document");

        sb.append("Source: ").append(title).append("\n");
        sb.append("Type: ").append(type).append("\n\n");
        sb.append(doc.getText());

        return sb.toString();
    }

    private int estimateTokens(String text) {
        return text != null ? text.length() / 4 : 0;
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}

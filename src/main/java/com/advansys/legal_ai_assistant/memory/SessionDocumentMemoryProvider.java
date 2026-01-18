package com.advansys.legal_ai_assistant.memory;

import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Memory provider for session-scoped documents.
 * Handles user-uploaded documents with improved retrieval and fallback mechanisms.
 */
@Component
public class SessionDocumentMemoryProvider implements MemoryProvider {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentMemoryProvider.class);

    // Patterns that indicate user is referring to an uploaded document
    private static final List<Pattern> DOCUMENT_REFERENCE_PATTERNS = Arrays.asList(
        Pattern.compile("(?i)\\b(this|the|my|uploaded?)\\s+(document|file|pdf|doc)\\b"),
        Pattern.compile("(?i)\\b(in|from|according to)\\s+(this|the|my)\\s+(document|file)\\b"),
        Pattern.compile("(?i)\\bwhat\\s+(is|are|does).*\\b(document|file|law|article|section)\\b"),
        Pattern.compile("(?i)\\b(first|second|third|\\d+)\\s+(law|article|section|chapter)\\b"),
        Pattern.compile("(?i)\\bsummarize|explain|describe\\b.*\\b(document|file|content)\\b")
    );

    private final SessionDocumentStore documentStore;
    private final EmbeddingModel embeddingModel;
    private final MemoryConfig config;

    public SessionDocumentMemoryProvider(
            SessionDocumentStore documentStore,
            EmbeddingModel embeddingModel,
            MemoryConfig config) {
        this.documentStore = documentStore;
        this.embeddingModel = embeddingModel;
        this.config = config;
    }

    @Override
    public MemoryType getMemoryType() {
        return MemoryType.SESSION_DOCUMENT;
    }

    @Override
    public List<MemoryContext> retrieve(String sessionId, String query, int maxTokens) {
        log.debug("Retrieving session documents for session '{}', query: '{}', maxTokens: {}",
            sessionId, truncate(query, 50), maxTokens);

        List<SessionDocumentChunk> chunks = documentStore.getChunks(sessionId);
        if (chunks.isEmpty()) {
            log.debug("No session document chunks for session '{}'", sessionId);
            return Collections.emptyList();
        }

        List<MemoryContext> contexts = new ArrayList<>();
        int usedTokens = 0;

        // ALWAYS include document headers first (first chunk of each document)
        // This ensures the LLM always knows what documents are available
        if (config.isAlwaysIncludeDocumentHeaders()) {
            int headerBudget = Math.min(config.getDocumentHeaderTokenBudget(), maxTokens / 2);
            List<MemoryContext> headers = getDocumentHeaders(chunks, headerBudget);
            contexts.addAll(headers);
            usedTokens = headers.stream().mapToInt(MemoryContext::getEstimatedTokens).sum();
            log.debug("Included {} document headers ({} tokens)", headers.size(), usedTokens);
        }

        int remainingTokens = maxTokens - usedTokens;

        // Check if query explicitly references documents
        boolean explicitDocumentReference = isDocumentReference(query);
        log.debug("Explicit document reference detected: {}", explicitDocumentReference);

        // Generate query embedding
        float[] queryEmbedding;
        try {
            queryEmbedding = embeddingModel.embed(query);
        } catch (Exception e) {
            log.error("Failed to generate query embedding: {}", e.getMessage());
            // Fallback to returning document content without semantic search
            if (explicitDocumentReference || config.isAlwaysIncludeDocumentHeaders()) {
                List<MemoryContext> fallback = getFallbackContext(sessionId, chunks, remainingTokens);
                contexts.addAll(fallback);
            }
            return contexts;
        }

        // Get IDs of chunks already included as headers
        Set<String> includedChunkIds = contexts.stream()
            .map(c -> (String) c.getMetadata("chunk_id"))
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

        // Calculate similarity scores for remaining chunks
        List<ScoredChunk> scoredChunks = chunks.stream()
            .filter(SessionDocumentChunk::hasEmbedding)
            .filter(chunk -> !includedChunkIds.contains(chunk.getId()))
            .map(chunk -> new ScoredChunk(chunk, cosineSimilarity(queryEmbedding, chunk.getEmbedding())))
            .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
            .toList();

        // Determine effective threshold based on context
        double effectiveThreshold = config.getSessionDocumentThreshold();
        if (explicitDocumentReference) {
            // Lower threshold significantly when user explicitly references documents
            effectiveThreshold = Math.min(effectiveThreshold, 0.2);
            log.debug("Using lowered threshold {} for explicit document reference", effectiveThreshold);
        }

        // Filter by threshold
        final double threshold = effectiveThreshold;
        List<ScoredChunk> relevantChunks = scoredChunks.stream()
            .filter(sc -> sc.score >= threshold)
            .toList();

        log.debug("Found {} chunks above threshold {} (total chunks: {})",
            relevantChunks.size(), threshold, scoredChunks.size());

        // If no chunks match but user explicitly references document, use fallback
        if (relevantChunks.isEmpty() && explicitDocumentReference && config.isEnableDocumentFallback()) {
            log.info("No chunks above threshold but explicit reference detected - using fallback");
            List<MemoryContext> fallback = getFallbackContext(sessionId, chunks, remainingTokens);
            // Only add chunks not already included
            for (MemoryContext ctx : fallback) {
                String chunkId = (String) ctx.getMetadata("chunk_id");
                if (chunkId == null || !includedChunkIds.contains(chunkId)) {
                    contexts.add(ctx);
                }
            }
            return contexts;
        }

        // Add relevant chunks within token limits
        contexts.addAll(buildContexts(relevantChunks, remainingTokens));
        return contexts;
    }

    /**
     * Gets the first chunk of each document as a "header" so the LLM always knows what documents exist.
     */
    private List<MemoryContext> getDocumentHeaders(List<SessionDocumentChunk> chunks, int maxTokens) {
        // Group chunks by document
        Map<String, List<SessionDocumentChunk>> byDocument = chunks.stream()
            .collect(Collectors.groupingBy(SessionDocumentChunk::getDocumentId));

        List<MemoryContext> headers = new ArrayList<>();
        int tokenCount = 0;

        for (Map.Entry<String, List<SessionDocumentChunk>> entry : byDocument.entrySet()) {
            List<SessionDocumentChunk> docChunks = entry.getValue();

            // Get the first chunk (chunk index 0 or lowest)
            SessionDocumentChunk firstChunk = docChunks.stream()
                .min(Comparator.comparingInt(SessionDocumentChunk::getChunkIndex))
                .orElse(null);

            if (firstChunk == null) continue;

            int chunkTokens = estimateTokens(firstChunk.getText());
            if (tokenCount + chunkTokens > maxTokens) {
                // Try to include at least a truncated version
                if (headers.isEmpty() && chunkTokens > 0) {
                    String truncatedText = truncateToTokens(firstChunk.getText(), maxTokens - tokenCount);
                    MemoryContext ctx = MemoryContext.builder()
                        .id("session-doc-header-" + firstChunk.getId())
                        .type(MemoryType.SESSION_DOCUMENT)
                        .content(truncatedText)
                        .relevanceScore(1.0) // Headers are always relevant
                        .priority(0) // Highest priority
                        .timestamp(Instant.now())
                        .metadata("file_name", firstChunk.getMetadata().getOrDefault("file_name", "Unknown"))
                        .metadata("document_id", firstChunk.getDocumentId())
                        .metadata("chunk_id", firstChunk.getId())
                        .metadata("chunk_index", firstChunk.getChunkIndex())
                        .metadata("is_header", true)
                        .build();
                    headers.add(ctx);
                }
                break;
            }

            MemoryContext ctx = MemoryContext.builder()
                .id("session-doc-header-" + firstChunk.getId())
                .type(MemoryType.SESSION_DOCUMENT)
                .content(firstChunk.getText())
                .relevanceScore(1.0) // Headers are always relevant
                .priority(0) // Highest priority
                .timestamp(Instant.now())
                .metadata("file_name", firstChunk.getMetadata().getOrDefault("file_name", "Unknown"))
                .metadata("document_id", firstChunk.getDocumentId())
                .metadata("chunk_id", firstChunk.getId())
                .metadata("chunk_index", firstChunk.getChunkIndex())
                .metadata("is_header", true)
                .build();

            headers.add(ctx);
            tokenCount += chunkTokens;
        }

        return headers;
    }

    /**
     * Truncates text to approximately the given number of tokens.
     */
    private String truncateToTokens(String text, int maxTokens) {
        if (maxTokens <= 0) return "";
        // Rough estimate: 4 chars per token
        int maxChars = maxTokens * 4;
        if (text.length() <= maxChars) return text;
        return text.substring(0, maxChars) + "...";
    }

    /**
     * Gets fallback context when semantic search fails but user references documents.
     * Returns the beginning of each document (most likely to contain key information).
     */
    private List<MemoryContext> getFallbackContext(String sessionId, List<SessionDocumentChunk> chunks, int maxTokens) {
        log.info("Using fallback context retrieval for session '{}'", sessionId);

        // Group chunks by document
        Map<String, List<SessionDocumentChunk>> byDocument = chunks.stream()
            .collect(Collectors.groupingBy(SessionDocumentChunk::getDocumentId));

        List<MemoryContext> contexts = new ArrayList<>();
        int tokenCount = 0;

        // For each document, get the first few chunks (beginning of document)
        for (Map.Entry<String, List<SessionDocumentChunk>> entry : byDocument.entrySet()) {
            List<SessionDocumentChunk> docChunks = entry.getValue();

            // Sort by chunk index to get document order
            docChunks.sort(Comparator.comparingInt(SessionDocumentChunk::getChunkIndex));

            // Take first chunks up to ~2000 tokens per document
            int docTokens = 0;
            int maxDocTokens = maxTokens / Math.max(1, byDocument.size());

            for (SessionDocumentChunk chunk : docChunks) {
                int chunkTokens = estimateTokens(chunk.getText());

                if (tokenCount + chunkTokens > maxTokens || docTokens + chunkTokens > maxDocTokens) {
                    break;
                }

                MemoryContext ctx = chunkToContext(chunk, 0.7); // High score for fallback
                contexts.add(ctx);
                tokenCount += chunkTokens;
                docTokens += chunkTokens;
            }
        }

        log.info("Fallback retrieved {} contexts ({} tokens) from {} documents",
            contexts.size(), tokenCount, byDocument.size());

        return contexts;
    }

    /**
     * Builds MemoryContext list from scored chunks within token budget.
     */
    private List<MemoryContext> buildContexts(List<ScoredChunk> scoredChunks, int maxTokens) {
        List<MemoryContext> contexts = new ArrayList<>();
        int tokenCount = 0;

        for (ScoredChunk sc : scoredChunks) {
            int chunkTokens = estimateTokens(sc.chunk.getText());

            if (tokenCount + chunkTokens > maxTokens) {
                break;
            }

            MemoryContext ctx = chunkToContext(sc.chunk, sc.score);
            contexts.add(ctx);
            tokenCount += chunkTokens;
        }

        return contexts;
    }

    /**
     * Converts a chunk to a MemoryContext.
     */
    private MemoryContext chunkToContext(SessionDocumentChunk chunk, double score) {
        String fileName = (String) chunk.getMetadata().getOrDefault("file_name", "Unknown");

        return MemoryContext.builder()
            .id("session-doc-" + chunk.getId())
            .type(MemoryType.SESSION_DOCUMENT)
            .content(chunk.getText())
            .relevanceScore(score)
            .priority(1) // High priority for session documents
            .timestamp(Instant.now())
            .metadata("file_name", fileName)
            .metadata("document_id", chunk.getDocumentId())
            .metadata("chunk_id", chunk.getId())
            .metadata("chunk_index", chunk.getChunkIndex())
            .build();
    }

    @Override
    public void store(String sessionId, MemoryContext context) {
        // Session documents are stored via SessionDocumentIngestionService
        // This provider is read-only
        log.debug("Store called on SessionDocumentMemoryProvider - delegating to SessionDocumentStore");
    }

    @Override
    public void clear(String sessionId) {
        // Clearing is handled by SessionDocumentCleanupService
        log.debug("Clear called on SessionDocumentMemoryProvider for session '{}'", sessionId);
    }

    @Override
    public int getTokenUsage(String sessionId) {
        return documentStore.getChunks(sessionId).stream()
            .mapToInt(c -> estimateTokens(c.getText()))
            .sum();
    }

    @Override
    public boolean hasContent(String sessionId) {
        return documentStore.hasDocuments(sessionId);
    }

    /**
     * Gets all documents for a session.
     */
    public List<SessionDocument> getDocuments(String sessionId) {
        return documentStore.getDocuments(sessionId);
    }

    /**
     * Checks if a query appears to reference uploaded documents.
     */
    private boolean isDocumentReference(String query) {
        if (query == null) return false;

        return DOCUMENT_REFERENCE_PATTERNS.stream()
            .anyMatch(pattern -> pattern.matcher(query).find());
    }

    /**
     * Calculates cosine similarity between two vectors.
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private int estimateTokens(String text) {
        return text != null ? text.length() / 4 : 0;
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    private record ScoredChunk(SessionDocumentChunk chunk, double score) {}
}

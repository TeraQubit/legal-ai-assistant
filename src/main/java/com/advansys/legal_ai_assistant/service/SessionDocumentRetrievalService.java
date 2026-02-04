package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.cache.CachedDocumentService;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for retrieving relevant context from session-scoped documents.
 * Performs in-memory vector similarity search on session document chunks.
 */
@Service
public class SessionDocumentRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentRetrievalService.class);

    private final SessionDocumentStore documentStore;
    private final CachedDocumentService cachedDocumentService;
    private final EmbeddingModel embeddingModel;
    private final int topK;
    private final double similarityThreshold;

    public SessionDocumentRetrievalService(
            SessionDocumentStore documentStore,
            CachedDocumentService cachedDocumentService,
            EmbeddingModel embeddingModel,
            @Value("${rag.retrieval.top-k:5}") int topK,
            @Value("${rag.retrieval.similarity-threshold:0.7}") double similarityThreshold) {
        this.documentStore = documentStore;
        this.cachedDocumentService = cachedDocumentService;
        this.embeddingModel = embeddingModel;
        this.topK = topK;
        this.similarityThreshold = similarityThreshold;
    }

    /**
     * Retrieves relevant context from session documents for the given query.
     *
     * @param sessionId The chat session ID
     * @param query The user's query
     * @return Formatted context string, or null if no relevant documents found
     */
    public String retrieveSessionContext(String sessionId, String query) {
        return retrieveSessionContext(sessionId, null, query);
    }

    /**
     * Retrieves relevant context from session documents for the given query with user filtering.
     */
    public String retrieveSessionContext(String sessionId, String userId, String query) {
        List<SessionDocumentChunk> chunks = cachedDocumentService.getChunks(sessionId, userId);

        if (chunks.isEmpty()) {
            log.debug("No session documents for session '{}'", sessionId);
            return null;
        }

        // Generate query embedding
        float[] queryEmbedding;
        try {
            queryEmbedding = embeddingModel.embed(query);
        } catch (Exception e) {
            log.error("Failed to generate query embedding: {}", e.getMessage());
            return null;
        }

        // Find similar chunks
        List<ScoredChunk> scoredChunks = chunks.stream()
            .map(chunk -> new ChunkEmbedding(chunk, cachedDocumentService.getEmbedding(chunk)))
            .filter(sc -> sc.embedding() != null && sc.embedding().length > 0)
            .map(sc -> new ScoredChunk(sc.chunk(), cosineSimilarity(queryEmbedding, sc.embedding())))
            .filter(sc -> sc.score >= similarityThreshold)
            .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
            .limit(topK)
            .toList();

        if (scoredChunks.isEmpty()) {
            log.debug("No relevant session documents found for query in session '{}'", sessionId);
            return null;
        }

        // Format context
        String context = formatContext(scoredChunks);

        log.info("Retrieved {} relevant session document chunks for session '{}' (query: '{}')",
            scoredChunks.size(), sessionId, truncate(query, 50));

        return context;
    }

    /**
     * Formats the retrieved chunks into a context string for the LLM.
     */
    private String formatContext(List<ScoredChunk> scoredChunks) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== UPLOADED DOCUMENTS CONTEXT ===\n\n");

        for (int i = 0; i < scoredChunks.size(); i++) {
            ScoredChunk sc = scoredChunks.get(i);
            SessionDocumentChunk chunk = sc.chunk();

            String fileName = (String) chunk.getMetadata().getOrDefault("file_name", "Unknown");

            sb.append("--- Source ").append(i + 1).append(": ").append(fileName).append(" ---\n");
            sb.append(chunk.getText()).append("\n\n");
        }

        sb.append("=== END OF UPLOADED DOCUMENTS ===");

        return sb.toString();
    }

    /**
     * Calculates cosine similarity between two vectors.
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length) {
            log.warn("Vector dimension mismatch: {} vs {}", a.length, b.length);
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

    /**
     * Checks if a session has any uploaded documents.
     */
    public boolean hasSessionDocuments(String sessionId) {
        return hasSessionDocuments(sessionId, null);
    }

    public boolean hasSessionDocuments(String sessionId, String userId) {
        return documentStore.hasDocuments(sessionId, userId);
    }

    /**
     * Gets all documents for a session.
     */
    public List<SessionDocument> getSessionDocuments(String sessionId) {
        return getSessionDocuments(sessionId, null);
    }

    public List<SessionDocument> getSessionDocuments(String sessionId, String userId) {
        return cachedDocumentService.getDocuments(sessionId, userId);
    }

    /**
     * Gets the number of chunks for a session.
     */
    public int getSessionChunkCount(String sessionId) {
        return getSessionChunkCount(sessionId, null);
    }

    public int getSessionChunkCount(String sessionId, String userId) {
        return documentStore.getChunkCount(sessionId, userId);
    }

    private String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    /**
     * Helper record for scoring chunks.
     */
    private record ScoredChunk(SessionDocumentChunk chunk, double score) {}

    private record ChunkEmbedding(SessionDocumentChunk chunk, float[] embedding) {}
}

package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import com.advansys.legal_ai_assistant.cache.CachedDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessionDocumentRetrievalServiceTest {

    @Mock
    private SessionDocumentStore documentStore;

    @Mock
    private CachedDocumentService cachedDocumentService;

    @Mock
    private EmbeddingModel embeddingModel;

    private SessionDocumentRetrievalService retrievalService;

    @BeforeEach
    void setUp() {
        retrievalService = new SessionDocumentRetrievalService(
            documentStore,
            cachedDocumentService,
            embeddingModel,
            3,    // topK
            0.7   // similarityThreshold
        );
    }

    @Test
    void retrieveSessionContext_shouldReturnRelevantChunks() {
        // Arrange
        String sessionId = "session-123";
        String query = "What are the payment terms?";

        // Create chunks with embeddings (simulating similar vectors)
        SessionDocumentChunk chunk1 = createChunkWithEmbedding("doc-1", sessionId, 0,
            "Payment terms: Net 30 days from invoice date.",
            new float[]{0.8f, 0.1f, 0.1f}); // Similar to query
        SessionDocumentChunk chunk2 = createChunkWithEmbedding("doc-1", sessionId, 1,
            "Delivery shall be within 5 business days.",
            new float[]{0.1f, 0.8f, 0.1f}); // Different topic
        SessionDocumentChunk chunk3 = createChunkWithEmbedding("doc-2", sessionId, 0,
            "Payment must be made via bank transfer.",
            new float[]{0.75f, 0.15f, 0.1f}); // Also similar to query

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunk1, chunk2, chunk3));
        when(cachedDocumentService.getEmbedding(chunk1)).thenReturn(chunk1.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk2)).thenReturn(chunk2.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk3)).thenReturn(chunk3.getEmbedding());
        when(embeddingModel.embed(query)).thenReturn(new float[]{0.85f, 0.1f, 0.05f});

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert
        assertNotNull(context);
        assertTrue(context.contains("Payment terms"));
        assertTrue(context.contains("Payment must be made"));
        assertTrue(context.contains("UPLOADED DOCUMENTS")); // Header
    }

    @Test
    void retrieveSessionContext_shouldReturnNullWhenNoDocuments() {
        // Arrange
        String sessionId = "empty-session";
        String query = "Any query";

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of());

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert
        assertNull(context);
        verify(embeddingModel, never()).embed(anyString()); // No need to generate embedding
    }

    @Test
    void retrieveSessionContext_shouldFilterBySimilarityThreshold() {
        // Arrange
        String sessionId = "session-123";
        String query = "Specific question";

        // Create chunk with low similarity
        SessionDocumentChunk chunk = createChunkWithEmbedding("doc-1", sessionId, 0,
            "Completely unrelated content about cats.",
            new float[]{0.1f, 0.1f, 0.8f}); // Very different from query

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunk));
        when(cachedDocumentService.getEmbedding(chunk)).thenReturn(chunk.getEmbedding());
        when(embeddingModel.embed(query)).thenReturn(new float[]{0.8f, 0.1f, 0.1f});

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert - should be null because similarity is below threshold
        assertNull(context);
    }

    @Test
    void retrieveSessionContext_shouldRespectTopKLimit() {
        // Arrange
        String sessionId = "session-123";
        String query = "Common topic";

        // Create 5 similar chunks
        float[] queryEmbedding = new float[]{0.8f, 0.1f, 0.1f};
        SessionDocumentChunk chunk1 = createChunkWithEmbedding("doc-1", sessionId, 0, "Content 1", new float[]{0.79f, 0.11f, 0.1f});
        SessionDocumentChunk chunk2 = createChunkWithEmbedding("doc-1", sessionId, 1, "Content 2", new float[]{0.78f, 0.12f, 0.1f});
        SessionDocumentChunk chunk3 = createChunkWithEmbedding("doc-1", sessionId, 2, "Content 3", new float[]{0.77f, 0.13f, 0.1f});
        SessionDocumentChunk chunk4 = createChunkWithEmbedding("doc-1", sessionId, 3, "Content 4", new float[]{0.76f, 0.14f, 0.1f});
        SessionDocumentChunk chunk5 = createChunkWithEmbedding("doc-1", sessionId, 4, "Content 5", new float[]{0.75f, 0.15f, 0.1f});

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunk1, chunk2, chunk3, chunk4, chunk5));
        when(cachedDocumentService.getEmbedding(chunk1)).thenReturn(chunk1.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk2)).thenReturn(chunk2.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk3)).thenReturn(chunk3.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk4)).thenReturn(chunk4.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunk5)).thenReturn(chunk5.getEmbedding());
        when(embeddingModel.embed(query)).thenReturn(queryEmbedding);

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert - should only contain top 3 (topK=3)
        assertNotNull(context);
        assertTrue(context.contains("Content 1"));
        assertTrue(context.contains("Content 2"));
        assertTrue(context.contains("Content 3"));
        assertFalse(context.contains("Content 4"));
        assertFalse(context.contains("Content 5"));
    }

    @Test
    void retrieveSessionContext_shouldSkipChunksWithoutEmbeddings() {
        // Arrange
        String sessionId = "session-123";
        String query = "Question";

        SessionDocumentChunk chunkWithEmbedding = createChunkWithEmbedding("doc-1", sessionId, 0,
            "Content with embedding", new float[]{0.8f, 0.1f, 0.1f});
        SessionDocumentChunk chunkWithoutEmbedding = new SessionDocumentChunk("doc-1", sessionId, 1, "Content without embedding");
        // No embedding set

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunkWithEmbedding, chunkWithoutEmbedding));
        when(cachedDocumentService.getEmbedding(chunkWithEmbedding)).thenReturn(chunkWithEmbedding.getEmbedding());
        when(cachedDocumentService.getEmbedding(chunkWithoutEmbedding)).thenReturn(null);
        when(embeddingModel.embed(query)).thenReturn(new float[]{0.8f, 0.1f, 0.1f});

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert
        assertNotNull(context);
        assertTrue(context.contains("Content with embedding"));
        assertFalse(context.contains("Content without embedding"));
    }

    @Test
    void hasSessionDocuments_shouldReturnTrueWhenDocumentsExist() {
        // Arrange
        String sessionId = "session-123";
        when(documentStore.hasDocuments(sessionId, null)).thenReturn(true);

        // Act & Assert
        assertTrue(retrievalService.hasSessionDocuments(sessionId));
    }

    @Test
    void hasSessionDocuments_shouldReturnFalseWhenNoDocuments() {
        // Arrange
        String sessionId = "empty-session";
        when(documentStore.hasDocuments(sessionId, null)).thenReturn(false);

        // Act & Assert
        assertFalse(retrievalService.hasSessionDocuments(sessionId));
    }

    @Test
    void retrieveSessionContext_shouldHandleEmbeddingError() {
        // Arrange
        String sessionId = "session-123";
        String query = "Question";

        SessionDocumentChunk chunk = createChunkWithEmbedding("doc-1", sessionId, 0,
            "Some content", new float[]{0.8f, 0.1f, 0.1f});

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunk));
        when(embeddingModel.embed(query)).thenThrow(new RuntimeException("Embedding service unavailable"));

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert - should handle gracefully
        assertNull(context);
    }

    @Test
    void retrieveSessionContext_shouldIncludeSourceMetadata() {
        // Arrange
        String sessionId = "session-123";
        String query = "Question";

        SessionDocumentChunk chunk = createChunkWithEmbedding("doc-1", sessionId, 0,
            "Important contract clause", new float[]{0.8f, 0.1f, 0.1f});
        chunk.addMetadata("file_name", "contract.pdf");

        when(cachedDocumentService.getChunks(sessionId, null)).thenReturn(List.of(chunk));
        when(cachedDocumentService.getEmbedding(chunk)).thenReturn(chunk.getEmbedding());
        when(embeddingModel.embed(query)).thenReturn(new float[]{0.8f, 0.1f, 0.1f});

        // Act
        String context = retrievalService.retrieveSessionContext(sessionId, query);

        // Assert
        assertNotNull(context);
        assertTrue(context.contains("contract.pdf")); // Source should be included
    }

    @Test
    void getSessionDocuments_shouldDelegateToStore() {
        // Arrange
        String sessionId = "session-123";
        SessionDocument doc = new SessionDocument(sessionId, "test.pdf", "application/pdf", 1024);
        when(cachedDocumentService.getDocuments(sessionId, null)).thenReturn(List.of(doc));

        // Act
        List<SessionDocument> result = retrievalService.getSessionDocuments(sessionId);

        // Assert
        assertEquals(1, result.size());
        assertEquals("test.pdf", result.get(0).getOriginalFileName());
    }

    private SessionDocumentChunk createChunkWithEmbedding(
            String documentId, String sessionId, int chunkIndex, String text, float[] embedding) {
        SessionDocumentChunk chunk = new SessionDocumentChunk(documentId, sessionId, chunkIndex, text);
        chunk.setEmbedding(embedding);
        return chunk;
    }
}

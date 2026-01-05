package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.model.SessionDocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service for ingesting session-scoped documents.
 * Handles file storage, text extraction, chunking, and embedding generation.
 */
@Service
public class SessionDocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentIngestionService.class);

    private static final Set<String> SUPPORTED_CONTENT_TYPES = Set.of(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword",
        "text/plain"
    );

    private final SessionDocumentStore documentStore;
    private final SessionDocumentStorageService storageService;
    private final HybridOCRService hybridOCRService;
    private final ChunkingService chunkingService;
    private final EmbeddingModel embeddingModel;
    private final int maxDocsPerSession;
    private final long maxFileSize;

    public SessionDocumentIngestionService(
            SessionDocumentStore documentStore,
            SessionDocumentStorageService storageService,
            HybridOCRService hybridOCRService,
            ChunkingService chunkingService,
            EmbeddingModel embeddingModel,
            @Value("${legal.session-documents.max-per-session:5}") int maxDocsPerSession,
            @Value("${legal.session-documents.max-size:26214400}") long maxFileSize) {
        this.documentStore = documentStore;
        this.storageService = storageService;
        this.hybridOCRService = hybridOCRService;
        this.chunkingService = chunkingService;
        this.embeddingModel = embeddingModel;
        this.maxDocsPerSession = maxDocsPerSession;
        this.maxFileSize = maxFileSize;
    }

    /**
     * Ingests a document for a chat session.
     *
     * @param sessionId The chat session ID
     * @param file The uploaded file
     * @return The created SessionDocument with processing status
     */
    public SessionDocument ingestDocument(String sessionId, MultipartFile file) throws IOException {
        log.info("Starting document ingestion for session '{}': {}", sessionId, file.getOriginalFilename());

        // Validate file
        validateFile(file, sessionId);

        // Create document record
        SessionDocument document = new SessionDocument(
            sessionId,
            file.getOriginalFilename(),
            file.getContentType(),
            file.getSize()
        );

        try {
            // Store file
            String storedFileName = storageService.storeFile(sessionId, file);
            document.setStoredFileName(storedFileName);
            document.markAsProcessing();

            // Add to store (so it shows up even if processing fails)
            documentStore.addDocument(sessionId, document);

            // Extract text
            Resource fileResource = storageService.loadFile(sessionId, storedFileName);
            HybridOCRService.ExtractionResult extractionResult =
                hybridOCRService.extractText(fileResource, file.getContentType());

            if (!extractionResult.success() || !extractionResult.hasText()) {
                document.markAsFailed("Failed to extract text: " +
                    (extractionResult.error() != null ? extractionResult.error() : "No text extracted"));
                documentStore.updateDocument(sessionId, document);
                return document;
            }

            document.setExtractedText(extractionResult.text());

            // Chunk the document
            List<Document> chunks = chunkDocument(document, extractionResult.text());

            // Generate embeddings and store chunks
            for (int i = 0; i < chunks.size(); i++) {
                Document chunk = chunks.get(i);
                SessionDocumentChunk sessionChunk = createChunkWithEmbedding(
                    document, sessionId, i, chunk.getText());
                document.addChunk(sessionChunk);
                documentStore.addChunk(sessionId, sessionChunk);
            }

            document.markAsCompleted();
            documentStore.updateDocument(sessionId, document);

            log.info("Successfully ingested document '{}' with {} chunks for session '{}'",
                file.getOriginalFilename(), document.getChunkCount(), sessionId);

            return document;

        } catch (Exception e) {
            log.error("Failed to ingest document '{}' for session '{}': {}",
                file.getOriginalFilename(), sessionId, e.getMessage(), e);
            document.markAsFailed("Processing error: " + e.getMessage());
            documentStore.updateDocument(sessionId, document);
            return document;
        }
    }

    private void validateFile(MultipartFile file, String sessionId) {
        // Check content type
        if (!isSupportedFileType(file.getContentType())) {
            throw new IllegalArgumentException(
                "Unsupported file type: " + file.getContentType() +
                ". Supported types: PDF, DOCX, DOC, TXT");
        }

        // Check file size
        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException(
                "File too large: " + (file.getSize() / 1024 / 1024) + "MB. " +
                "Maximum allowed: " + (maxFileSize / 1024 / 1024) + "MB");
        }

        // Check document limit per session
        int currentCount = documentStore.getDocumentCount(sessionId);
        if (currentCount >= maxDocsPerSession) {
            throw new IllegalStateException(
                "Maximum documents per session reached (" + maxDocsPerSession + "). " +
                "Please remove some documents before uploading more.");
        }
    }

    private List<Document> chunkDocument(SessionDocument document, String text) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("document_id", document.getId());
        metadata.put("file_name", document.getOriginalFileName());
        metadata.put("session_id", document.getSessionId());
        metadata.put("content_type", document.getContentType());

        Document doc = new Document(text);
        return chunkingService.chunkDocuments(List.of(doc), metadata);
    }

    private SessionDocumentChunk createChunkWithEmbedding(
            SessionDocument document, String sessionId, int chunkIndex, String text) {

        SessionDocumentChunk chunk = new SessionDocumentChunk(
            document.getId(),
            sessionId,
            chunkIndex,
            text
        );

        // Generate embedding
        try {
            float[] embedding = embeddingModel.embed(text);
            chunk.setEmbedding(embedding);
        } catch (Exception e) {
            log.warn("Failed to generate embedding for chunk {}: {}", chunkIndex, e.getMessage());
            // Continue without embedding - retrieval will just not use this chunk
        }

        // Add metadata
        chunk.addMetadata("document_id", document.getId());
        chunk.addMetadata("file_name", document.getOriginalFileName());
        chunk.addMetadata("chunk_index", chunkIndex);

        return chunk;
    }

    /**
     * Deletes a document from the session.
     */
    public void deleteDocument(String sessionId, String documentId) throws IOException {
        SessionDocument document = documentStore.getDocument(sessionId, documentId);
        if (document == null) {
            log.warn("Document not found for deletion: session='{}', doc='{}'", sessionId, documentId);
            return;
        }

        // Delete file
        if (document.getStoredFileName() != null) {
            storageService.deleteFile(sessionId, document.getStoredFileName());
        }

        // Remove from store
        documentStore.removeDocument(sessionId, documentId);

        log.info("Deleted document '{}' from session '{}'", documentId, sessionId);
    }

    /**
     * Gets all documents for a session.
     */
    public List<SessionDocument> getSessionDocuments(String sessionId) {
        return documentStore.getDocuments(sessionId);
    }

    /**
     * Gets a specific document.
     */
    public SessionDocument getDocument(String sessionId, String documentId) {
        return documentStore.getDocument(sessionId, documentId);
    }

    /**
     * Clears all documents for a session.
     */
    public void clearSessionDocuments(String sessionId) throws IOException {
        storageService.deleteSessionFiles(sessionId);
        documentStore.removeSession(sessionId);
        log.info("Cleared all documents for session '{}'", sessionId);
    }

    /**
     * Checks if a content type is supported.
     */
    public boolean isSupportedFileType(String contentType) {
        return contentType != null && SUPPORTED_CONTENT_TYPES.contains(contentType);
    }

    /**
     * Gets the maximum allowed file size.
     */
    public long getMaxFileSize() {
        return maxFileSize;
    }

    /**
     * Gets the maximum documents per session.
     */
    public int getMaxDocsPerSession() {
        return maxDocsPerSession;
    }
}

package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.dto.DocumentClassification;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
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
    private final LanguageDetectionService languageDetectionService;
    private final DocumentClassificationService documentClassificationService;
    private final int maxDocsPerSession;
    private final long maxFileSize;

    public SessionDocumentIngestionService(
            SessionDocumentStore documentStore,
            SessionDocumentStorageService storageService,
            HybridOCRService hybridOCRService,
            ChunkingService chunkingService,
            EmbeddingModel embeddingModel,
            LanguageDetectionService languageDetectionService,
            DocumentClassificationService documentClassificationService,
            @Value("${legal.session-documents.max-per-session:5}") int maxDocsPerSession,
            @Value("${legal.session-documents.max-size:26214400}") long maxFileSize) {
        this.documentStore = documentStore;
        this.storageService = storageService;
        this.hybridOCRService = hybridOCRService;
        this.chunkingService = chunkingService;
        this.embeddingModel = embeddingModel;
        this.languageDetectionService = languageDetectionService;
        this.documentClassificationService = documentClassificationService;
        this.maxDocsPerSession = maxDocsPerSession;
        this.maxFileSize = maxFileSize;
    }

    /**
     * Ingests a document for a chat session using the default extraction strategy.
     *
     * @param sessionId The chat session ID
     * @param file The uploaded file
     * @return The created SessionDocument with processing status
     */
    public SessionDocument ingestDocument(String sessionId, MultipartFile file) throws IOException {
        return ingestDocument(sessionId, null, file, null);
    }

    /**
     * Ingests a document for a chat session using the default extraction strategy with user context.
     */
    public SessionDocument ingestDocument(String sessionId, String userId, MultipartFile file) throws IOException {
        return ingestDocument(sessionId, userId, file, null);
    }

    /**
     * Ingests a document for a chat session using the specified extraction strategy.
     *
     * @param sessionId The chat session ID
     * @param file The uploaded file
     * @param strategy The extraction strategy to use (null for default)
     * @return The created SessionDocument with processing status
     */
    public SessionDocument ingestDocument(String sessionId, String userId, MultipartFile file, ExtractionStrategy strategy) throws IOException {
        log.info("========== STARTING DOCUMENT INGESTION ==========");
        log.info("Session ID: {}", sessionId);
        log.info("User ID: {}", userId);
        log.info("File name: {}", file.getOriginalFilename());
        log.info("Content type: {}", file.getContentType());
        log.info("File size: {} bytes ({} KB)", file.getSize(), file.getSize() / 1024);

        // Validate file
        log.debug("Validating file...");
        validateFile(file, sessionId, userId);
        log.info("File validation passed");

        // Create document record
        SessionDocument document = new SessionDocument(
            sessionId,
            userId,
            file.getOriginalFilename(),
            file.getContentType(),
            file.getSize()
        );
        log.debug("Created document record with ID: {}", document.getId());

        try {
            // Store file
            log.info("Storing file to disk...");
            String storedFileName = storageService.storeFile(sessionId, file);
            document.setStoredFileName(storedFileName);
            document.markAsProcessing();
            log.info("File stored successfully as: {}", storedFileName);

            // Add to store (so it shows up even if processing fails)
            documentStore.addDocument(sessionId, userId, document);
            log.debug("Document added to in-memory store");

            // Extract text
            log.info("========== STARTING TEXT EXTRACTION ==========");
            log.info("Extraction strategy: {}", strategy != null ? strategy : "default");
            Resource fileResource = storageService.loadFile(sessionId, storedFileName);
            HybridOCRService.ExtractionResult extractionResult;
            if (strategy != null) {
                extractionResult = hybridOCRService.extractText(fileResource, file.getContentType(), strategy);
            } else {
                extractionResult = hybridOCRService.extractText(fileResource, file.getContentType());
            }

            if (!extractionResult.success() || !extractionResult.hasText()) {
                log.error("========== TEXT EXTRACTION FAILED ==========");
                log.error("Extraction success: {}", extractionResult.success());
                log.error("Has text: {}", extractionResult.hasText());
                log.error("Error message: {}", extractionResult.error());
                document.markAsFailed("Failed to extract text: " +
                    (extractionResult.error() != null ? extractionResult.error() : "No text extracted"));
                documentStore.updateDocument(sessionId, userId, document);
                return document;
            }

            log.info("========== TEXT EXTRACTION SUCCESSFUL ==========");
            log.info("Extraction method: {}", extractionResult.extractionMethod());
            log.info("Page count: {}", extractionResult.pageCount());
            log.info("Total characters extracted: {}", extractionResult.getTextLength());

            // Log the extracted text content
            String extractedText = extractionResult.text();
            log.info("========== EXTRACTED TEXT CONTENT (START) ==========");
            if (extractedText.length() <= 5000) {
                log.info("Full extracted text:\n{}", extractedText);
            } else {
                log.info("Extracted text (first 2500 chars):\n{}", extractedText.substring(0, 2500));
                log.info("... [truncated {} characters] ...", extractedText.length() - 5000);
                log.info("Extracted text (last 2500 chars):\n{}", extractedText.substring(extractedText.length() - 2500));
            }
            log.info("========== EXTRACTED TEXT CONTENT (END) ==========");

            document.setExtractedText(extractedText);

            // Detect language and classify document type
            try {
                LanguageCode detectedLang = languageDetectionService.detect(extractedText);
                document.setDetectedLanguage(detectedLang);

                DocumentClassification classification = documentClassificationService.classify(extractedText, detectedLang);
                document.setDetectedType(classification.detectedType());
                document.setClassificationConfidence(classification.confidence());
                log.info("Document classified: language={}, type={}, confidence={}",
                    detectedLang, classification.detectedType(), classification.confidence());
            } catch (Exception e) {
                log.warn("Document classification failed, defaulting to EN/OTHER: {}", e.getMessage());
                document.setDetectedLanguage(LanguageCode.EN);
                document.setDetectedType(com.advansys.legal_ai_assistant.dto.DocumentType.OTHER);
                document.setClassificationConfidence(0.0);
            }

            // Estimate OCR confidence based on extraction method
            double ocrConfidence = estimateOcrConfidence(extractionResult.extractionMethod(), extractedText);
            document.setOcrConfidence(ocrConfidence);
            if (ocrConfidence < 0.75) {
                log.warn("Low OCR confidence ({}) for document {} — extracted text quality may be poor",
                    ocrConfidence, document.getId());
            }

            // Save markdown file for PDF documents extracted via AI
            if (isPdfFile(file.getContentType()) && isAiExtractionMethod(extractionResult.extractionMethod())) {
                try {
                    String markdownFileName = storageService.saveMarkdownFile(
                        sessionId, file.getOriginalFilename(), extractedText);
                    document.setMarkdownFileName(markdownFileName);
                    log.info("Markdown file saved: {}", markdownFileName);
                } catch (IOException e) {
                    log.warn("Failed to save markdown file: {}", e.getMessage());
                    // Continue processing - markdown file is optional
                }
            }

            // Chunk the document
            log.info("========== STARTING DOCUMENT CHUNKING ==========");
            List<Document> chunks = chunkDocument(document, extractedText);
            log.info("Document chunked into {} pieces", chunks.size());

            // Log chunk details
            for (int i = 0; i < chunks.size(); i++) {
                Document chunk = chunks.get(i);
                log.debug("Chunk {}: {} characters", i, chunk.getText().length());
                if (log.isTraceEnabled()) {
                    log.trace("Chunk {} content preview: {}", i,
                        chunk.getText().substring(0, Math.min(200, chunk.getText().length())) + "...");
                }
            }

            // Generate embeddings and store chunks
            log.info("========== GENERATING EMBEDDINGS ==========");
            int successfulEmbeddings = 0;
            for (int i = 0; i < chunks.size(); i++) {
                Document chunk = chunks.get(i);
                log.debug("Processing chunk {}/{}", i + 1, chunks.size());
                SessionDocumentChunk sessionChunk = createChunkWithEmbedding(
                    document, sessionId, i, chunk.getText());
                document.addChunk(sessionChunk);
                documentStore.addChunk(sessionId, userId, sessionChunk);
                if (sessionChunk.hasEmbedding()) {
                    successfulEmbeddings++;
                }
            }
            log.info("Embedding generation complete: {}/{} chunks have embeddings",
                successfulEmbeddings, chunks.size());

            document.markAsCompleted();
            documentStore.updateDocument(sessionId, userId, document);

            log.info("========== DOCUMENT INGESTION COMPLETE ==========");
            log.info("Document ID: {}", document.getId());
            log.info("File: {}", file.getOriginalFilename());
            log.info("Session: {}", sessionId);
            log.info("Status: {}", document.getStatus());
            log.info("Total chunks: {}", document.getChunkCount());
            log.info("Extraction method: {}", extractionResult.extractionMethod());
            log.info("================================================");

            return document;

        } catch (Exception e) {
            log.error("========== DOCUMENT INGESTION FAILED ==========");
            log.error("File: {}", file.getOriginalFilename());
            log.error("Session: {}", sessionId);
            log.error("Error type: {}", e.getClass().getSimpleName());
            log.error("Error message: {}", e.getMessage());
            log.error("Stack trace:", e);
            log.error("================================================");
            document.markAsFailed("Processing error: " + e.getMessage());
            documentStore.updateDocument(sessionId, userId, document);
            return document;
        }
    }

    private void validateFile(MultipartFile file, String sessionId, String userId) {
        log.debug("Validating content type: {}", file.getContentType());
        // Check content type
        if (!isSupportedFileType(file.getContentType())) {
            log.warn("Rejected unsupported file type: {}", file.getContentType());
            throw new IllegalArgumentException(
                "Unsupported file type: " + file.getContentType() +
                ". Supported types: PDF, DOCX, DOC, TXT");
        }
        log.debug("Content type is supported");

        // Check file size
        log.debug("Validating file size: {} bytes (max: {} bytes)", file.getSize(), maxFileSize);
        if (file.getSize() > maxFileSize) {
            log.warn("Rejected file too large: {} bytes (max: {} bytes)", file.getSize(), maxFileSize);
            throw new IllegalArgumentException(
                "File too large: " + (file.getSize() / 1024 / 1024) + "MB. " +
                "Maximum allowed: " + (maxFileSize / 1024 / 1024) + "MB");
        }
        log.debug("File size is within limits");

        // Check document limit per session
        int currentCount = documentStore.getDocumentCount(sessionId, userId);
        log.debug("Current document count for session '{}': {} (max: {})",
            sessionId, currentCount, maxDocsPerSession);
        if (currentCount >= maxDocsPerSession) {
            log.warn("Rejected: session '{}' has reached document limit ({}/{})",
                sessionId, currentCount, maxDocsPerSession);
            throw new IllegalStateException(
                "Maximum documents per session reached (" + maxDocsPerSession + "). " +
                "Please remove some documents before uploading more.");
        }
        log.debug("Document count is within limits");
    }

    private List<Document> chunkDocument(SessionDocument document, String text) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("document_id", document.getId());
        metadata.put("file_name", document.getOriginalFileName());
        metadata.put("session_id", document.getSessionId());
        metadata.put("user_id", document.getUserId());
        metadata.put("content_type", document.getContentType());

        Document doc = new Document(text);
        return chunkingService.chunkDocuments(List.of(doc), metadata);
    }

    private SessionDocumentChunk createChunkWithEmbedding(
            SessionDocument document, String sessionId, int chunkIndex, String text) {

        log.debug("Creating chunk {} for document '{}' (session: {})",
            chunkIndex, document.getOriginalFileName(), sessionId);
        log.debug("Chunk {} text length: {} characters", chunkIndex, text.length());

        SessionDocumentChunk chunk = new SessionDocumentChunk(
            document.getId(),
            sessionId,
            chunkIndex,
            text
        );
        chunk.setUserId(document.getUserId());

        // Generate embedding
        try {
            log.debug("Generating embedding for chunk {}...", chunkIndex);
            long startTime = System.currentTimeMillis();
            float[] embedding = embeddingModel.embed(text);
            long duration = System.currentTimeMillis() - startTime;
            chunk.setEmbedding(embedding);
            log.debug("Embedding generated for chunk {} in {}ms (dimensions: {})",
                chunkIndex, duration, embedding.length);
        } catch (Exception e) {
            log.warn("Failed to generate embedding for chunk {}: {} - {}",
                chunkIndex, e.getClass().getSimpleName(), e.getMessage());
            // Continue without embedding - retrieval will just not use this chunk
        }

        // Add metadata
        chunk.addMetadata("document_id", document.getId());
        chunk.addMetadata("file_name", document.getOriginalFileName());
        chunk.addMetadata("chunk_index", chunkIndex);
        chunk.addMetadata("user_id", document.getUserId());

        return chunk;
    }

    /**
     * Deletes a document from the session.
     */
    public void deleteDocument(String sessionId, String documentId) throws IOException {
        deleteDocument(sessionId, null, documentId);
    }

    /**
     * Deletes a document from the session for a specific user.
     */
    public void deleteDocument(String sessionId, String userId, String documentId) throws IOException {
        log.info("========== DELETING DOCUMENT ==========");
        log.info("Session ID: {}", sessionId);
        log.info("User ID: {}", userId);
        log.info("Document ID: {}", documentId);

        SessionDocument document = documentStore.getDocument(sessionId, userId, documentId);
        if (document == null) {
            log.warn("Document not found for deletion: session='{}', doc='{}'", sessionId, documentId);
            return;
        }

        log.info("Found document: {} (status: {}, chunks: {})",
            document.getOriginalFileName(), document.getStatus(), document.getChunkCount());

        // Delete file
        if (document.getStoredFileName() != null) {
            log.debug("Deleting file from storage: {}", document.getStoredFileName());
            storageService.deleteFile(sessionId, document.getStoredFileName());
            log.debug("File deleted from storage");
        }

        // Remove from store
        log.debug("Removing document from in-memory store");
        documentStore.removeDocument(sessionId, userId, documentId);

        log.info("Successfully deleted document '{}' ({}) from session '{}'",
            document.getOriginalFileName(), documentId, sessionId);
        log.info("========================================");
    }

    /**
     * Gets all documents for a session.
     */
    public List<SessionDocument> getSessionDocuments(String sessionId) {
        return getSessionDocuments(sessionId, null);
    }

    /**
     * Gets all documents for a session filtered by userId.
     */
    public List<SessionDocument> getSessionDocuments(String sessionId, String userId) {
        List<SessionDocument> documents = documentStore.getDocuments(sessionId, userId);
        log.debug("Retrieved {} documents for session '{}'", documents.size(), sessionId);
        return documents;
    }

    /**
     * Gets a specific document.
     */
    public SessionDocument getDocument(String sessionId, String documentId) {
        return getDocument(sessionId, null, documentId);
    }

    /**
     * Gets a specific document for a user.
     */
    public SessionDocument getDocument(String sessionId, String userId, String documentId) {
        SessionDocument document = documentStore.getDocument(sessionId, userId, documentId);
        if (document != null) {
            log.debug("Retrieved document '{}' ({}) from session '{}'",
                document.getOriginalFileName(), documentId, sessionId);
        } else {
            log.debug("Document not found: session='{}', documentId='{}'", sessionId, documentId);
        }
        return document;
    }

    /**
     * Clears all documents for a session.
     */
    public void clearSessionDocuments(String sessionId) throws IOException {
        clearSessionDocuments(sessionId, null);
    }

    /**
     * Clears all documents for a session filtered by userId.
     */
    public void clearSessionDocuments(String sessionId, String userId) throws IOException {
        log.info("========== CLEARING SESSION DOCUMENTS ==========");
        log.info("Session ID: {}", sessionId);
        log.info("User ID: {}", userId);

        int docCount = documentStore.getDocumentCount(sessionId, userId);
        log.info("Documents to clear: {}", docCount);

        storageService.deleteSessionFiles(sessionId);
        log.debug("Files deleted from storage");

        if (userId == null) {
            documentStore.removeSession(sessionId);
            log.debug("Session removed from in-memory store");
        } else {
            List<SessionDocument> documents = documentStore.getDocuments(sessionId, userId);
            for (SessionDocument document : documents) {
                documentStore.removeDocument(sessionId, userId, document.getId());
            }
            log.debug("User documents removed from in-memory store");
        }

        log.info("Successfully cleared {} documents for session '{}'", docCount, sessionId);
        log.info("================================================");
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

    /**
     * Checks if the content type is a PDF file.
     */
    private boolean isPdfFile(String contentType) {
        return "application/pdf".equals(contentType);
    }

    /**
     * Checks if the extraction method is an AI-based method (gemini, claude, openai).
     */
    private boolean isAiExtractionMethod(String method) {
        return method != null && (
            method.equals("gemini") || 
            method.equals("claude") || 
            method.equals("openai")
        );
    }

    private double estimateOcrConfidence(String extractionMethod, String text) {
        if (isAiExtractionMethod(extractionMethod)) {
            return 0.95; // AI extraction is high quality
        }
        if ("tika".equalsIgnoreCase(extractionMethod)) {
            // Heuristic: check for garbled text indicators
            if (text == null || text.isBlank()) return 0.0;
            long controlChars = text.chars().filter(c -> c < 32 && c != '\n' && c != '\r' && c != '\t').count();
            double ratio = (double) controlChars / text.length();
            if (ratio > 0.05) return 0.5;
            if (ratio > 0.01) return 0.7;
            return 0.85;
        }
        return 0.8; // default
    }
}

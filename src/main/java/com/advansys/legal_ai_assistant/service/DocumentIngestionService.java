package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.exception.DocumentNotFoundException;
import com.advansys.legal_ai_assistant.exception.UnsupportedDocumentTypeException;
import com.advansys.legal_ai_assistant.model.DocumentType;
import com.advansys.legal_ai_assistant.model.LegalDocument;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.repository.LegalDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionService.class);

    private final DocumentStorageService storageService;
    private final DocumentParserService parserService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final LegalDocumentRepository documentRepository;

    public DocumentIngestionService(
            DocumentStorageService storageService,
            DocumentParserService parserService,
            ChunkingService chunkingService,
            EmbeddingService embeddingService,
            LegalDocumentRepository documentRepository) {
        this.storageService = storageService;
        this.parserService = parserService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.documentRepository = documentRepository;
    }

    @Transactional
    public LegalDocument ingestDocument(
            MultipartFile file,
            String title,
            String description,
            DocumentType documentType) {

        log.info("Starting ingestion of document: {}", file.getOriginalFilename());

        // 1. Validate file type
        if (!parserService.isSupported(file.getContentType())) {
            throw new UnsupportedDocumentTypeException(
                "Unsupported file type: " + file.getContentType());
        }

        // 2. Create document record
        LegalDocument legalDoc = new LegalDocument();
        legalDoc.setOriginalFileName(file.getOriginalFilename());
        legalDoc.setContentType(file.getContentType());
        legalDoc.setFileSize(file.getSize());
        legalDoc.setTitle(title != null && !title.isBlank() ? title : file.getOriginalFilename());
        legalDoc.setDescription(description);
        legalDoc.setDocumentType(documentType != null ? documentType : DocumentType.OTHER);
        legalDoc.setStatus(ProcessingStatus.PENDING);
        legalDoc.setUploadedAt(LocalDateTime.now());
        legalDoc.setFileName("pending");

        legalDoc = documentRepository.save(legalDoc);

        try {
            // 3. Store file
            String storedFileName = storageService.storeFile(file);
            legalDoc.setFileName(storedFileName);
            legalDoc.setStatus(ProcessingStatus.PROCESSING);
            documentRepository.save(legalDoc);

            // 4. Parse document
            Resource resource = storageService.loadFileAsResource(storedFileName);
            List<Document> parsedDocs = parserService.parseDocument(resource);

            // 5. Prepare metadata
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("document_id", legalDoc.getId());
            metadata.put("file_name", legalDoc.getOriginalFileName());
            metadata.put("document_type", legalDoc.getDocumentType().name());
            metadata.put("title", legalDoc.getTitle());

            // 6. Chunk documents
            List<Document> chunks = chunkingService.chunkDocuments(parsedDocs, metadata);

            // 7. Store embeddings
            embeddingService.storeDocuments(chunks);

            // 8. Update status
            legalDoc.setChunkCount(chunks.size());
            legalDoc.setStatus(ProcessingStatus.COMPLETED);
            legalDoc.setProcessedAt(LocalDateTime.now());

            log.info("Successfully ingested document {} with {} chunks",
                legalDoc.getId(), chunks.size());

        } catch (Exception e) {
            log.error("Failed to ingest document: {}", e.getMessage(), e);
            legalDoc.setStatus(ProcessingStatus.FAILED);
            legalDoc.setErrorMessage(e.getMessage());
        }

        return documentRepository.save(legalDoc);
    }

    @Transactional
    public void deleteDocument(String documentId) {
        LegalDocument doc = documentRepository.findById(documentId)
            .orElseThrow(() -> new DocumentNotFoundException(documentId));

        // Delete vectors
        try {
            embeddingService.deleteByDocumentId(documentId);
        } catch (Exception e) {
            log.warn("Failed to delete vectors for document {}: {}", documentId, e.getMessage());
        }

        // Delete file
        try {
            if (doc.getFileName() != null && !doc.getFileName().equals("pending")) {
                storageService.deleteFile(doc.getFileName());
            }
        } catch (IOException e) {
            log.warn("Failed to delete file: {}", e.getMessage());
        }

        // Delete record
        documentRepository.delete(doc);

        log.info("Deleted document: {}", documentId);
    }

    public List<LegalDocument> getAllDocuments() {
        return documentRepository.findAllByOrderByUploadedAtDesc();
    }

    public LegalDocument getDocument(String documentId) {
        return documentRepository.findById(documentId)
            .orElseThrow(() -> new DocumentNotFoundException(documentId));
    }
}

package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.SessionDocumentInfo;
import com.advansys.legal_ai_assistant.dto.SessionDocumentUploadResponse;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.service.SessionDocumentIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST controller for session document management.
 * Handles document upload, listing, and deletion for chat sessions.
 */
@RestController
@RequestMapping("/api/session/documents")
public class SessionDocumentController {

    private static final Logger log = LoggerFactory.getLogger(SessionDocumentController.class);

    private final SessionDocumentIngestionService ingestionService;

    public SessionDocumentController(SessionDocumentIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    /**
     * Uploads and processes a document for a chat session.
     *
     * @param file The document file to upload
     * @param sessionId The chat session ID
     * @return Upload response with processing status
     */
    @PostMapping("/upload")
    public ResponseEntity<SessionDocumentUploadResponse> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sessionId") String sessionId) {

        log.info("Received document upload request: session='{}', file='{}', size={}",
            sessionId, file.getOriginalFilename(), file.getSize());

        try {
            SessionDocument document = ingestionService.ingestDocument(sessionId, file);

            SessionDocumentUploadResponse response = SessionDocumentUploadResponse.success(document);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.warn("Invalid document upload: {}", e.getMessage());
            return ResponseEntity.badRequest()
                .body(SessionDocumentUploadResponse.error(file.getOriginalFilename(), e.getMessage()));

        } catch (IllegalStateException e) {
            log.warn("Document upload rejected: {}", e.getMessage());
            return ResponseEntity.badRequest()
                .body(SessionDocumentUploadResponse.error(file.getOriginalFilename(), e.getMessage()));

        } catch (Exception e) {
            log.error("Error uploading document: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                .body(SessionDocumentUploadResponse.error(file.getOriginalFilename(), e.getMessage()));
        }
    }

    /**
     * Gets all documents for a session.
     *
     * @param sessionId The chat session ID
     * @return List of document information
     */
    @GetMapping("/{sessionId}")
    public ResponseEntity<List<SessionDocumentInfo>> getSessionDocuments(
            @PathVariable String sessionId) {

        List<SessionDocument> documents = ingestionService.getSessionDocuments(sessionId);

        List<SessionDocumentInfo> response = documents.stream()
            .map(SessionDocumentInfo::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * Deletes a specific document from a session.
     *
     * @param sessionId The chat session ID
     * @param documentId The document ID to delete
     */
    @DeleteMapping("/{sessionId}/{documentId}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable String sessionId,
            @PathVariable String documentId) {

        log.info("Deleting document: session='{}', doc='{}'", sessionId, documentId);

        try {
            ingestionService.deleteDocument(sessionId, documentId);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Error deleting document: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Clears all documents for a session.
     *
     * @param sessionId The chat session ID
     */
    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> clearSessionDocuments(
            @PathVariable String sessionId) {

        log.info("Clearing all documents for session '{}'", sessionId);

        try {
            ingestionService.clearSessionDocuments(sessionId);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("Error clearing session documents: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}

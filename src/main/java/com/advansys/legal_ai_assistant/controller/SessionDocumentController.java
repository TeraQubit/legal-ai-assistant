package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.cache.CacheInvalidationService;
import com.advansys.legal_ai_assistant.dto.BilingualSummaryResponse;
import com.advansys.legal_ai_assistant.dto.DocumentClassification;
import com.advansys.legal_ai_assistant.dto.DocumentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.dto.RiskReportResponse;
import com.advansys.legal_ai_assistant.dto.SessionDocumentInfo;
import com.advansys.legal_ai_assistant.dto.SessionDocumentUploadResponse;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.metrics.QueryMetricsService;
import com.advansys.legal_ai_assistant.service.BilingualRiskReportService;
import com.advansys.legal_ai_assistant.service.BilingualSummaryService;
import com.advansys.legal_ai_assistant.service.ExtractionStrategy;
import com.advansys.legal_ai_assistant.service.SessionDocumentIngestionService;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import com.advansys.legal_ai_assistant.util.SessionIdUtils;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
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
    private final CacheInvalidationService cacheInvalidationService;
    private final AuthenticationHelper authenticationHelper;
    private final QueryMetricsService queryMetricsService;
    private final BilingualSummaryService summaryService;
    private final BilingualRiskReportService riskReportService;
    private final SessionDocumentStore documentStore;

    public SessionDocumentController(SessionDocumentIngestionService ingestionService,
                                     CacheInvalidationService cacheInvalidationService,
                                     AuthenticationHelper authenticationHelper,
                                     QueryMetricsService queryMetricsService,
                                     BilingualSummaryService summaryService,
                                     BilingualRiskReportService riskReportService,
                                     SessionDocumentStore documentStore) {
        this.ingestionService = ingestionService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.authenticationHelper = authenticationHelper;
        this.queryMetricsService = queryMetricsService;
        this.summaryService = summaryService;
        this.riskReportService = riskReportService;
        this.documentStore = documentStore;
    }

    /**
     * Uploads and processes a document for a chat session.
     *
     * @param file The document file to upload
     * @param sessionId The chat session ID
     * @param extractionStrategy Optional extraction strategy (auto, tika, claude, openai, gemini)
     * @return Upload response with processing status
     */
    @PostMapping("/upload")
    public ResponseEntity<SessionDocumentUploadResponse> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sessionId") String sessionId,
            @RequestParam(value = "extractionStrategy", required = false) String extractionStrategy) {

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);
        queryMetricsService.recordQuery("document");

        log.info("########## DOCUMENT UPLOAD REQUEST RECEIVED ##########");
        log.info("Endpoint: POST /api/session/documents/upload");
        log.info("Session ID: {}", userSessionId);
        log.info("File name: {}", file.getOriginalFilename());
        log.info("Content type: {}", file.getContentType());
        log.info("File size: {} bytes ({} KB)", file.getSize(), file.getSize() / 1024);
        log.info("File empty: {}", file.isEmpty());
        log.info("Extraction strategy: {}", extractionStrategy != null ? extractionStrategy : "default");

        // Parse extraction strategy
        ExtractionStrategy strategy = null;
        if (extractionStrategy != null && !extractionStrategy.isBlank()) {
            strategy = ExtractionStrategy.fromValue(extractionStrategy);
            log.info("Using extraction strategy: {}", strategy);
        }

        long startTime = System.currentTimeMillis();

        try {
            log.info("Starting document ingestion...");
            SessionDocument document = ingestionService.ingestDocument(userSessionId, user.getId().toString(), file, strategy);

            long duration = System.currentTimeMillis() - startTime;
            queryMetricsService.recordDocumentUpload();
            queryMetricsService.recordDocumentEmbeddings(document.getChunkCount(), Duration.ofMillis(duration));
            log.info("Document ingestion completed in {}ms", duration);
            log.info("Document status: {}", document.getStatus());
            log.info("Document ID: {}", document.getId());
            log.info("Chunk count: {}", document.getChunkCount());

            SessionDocumentUploadResponse response = SessionDocumentUploadResponse.success(document);
            log.info("Returning success response for document: {}", file.getOriginalFilename());
            log.info("########## DOCUMENT UPLOAD REQUEST COMPLETE ##########");
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            long duration = System.currentTimeMillis() - startTime;
            log.warn("Invalid document upload ({}ms): {} - {}", duration, e.getClass().getSimpleName(), e.getMessage());
            log.info("########## DOCUMENT UPLOAD REQUEST FAILED (VALIDATION) ##########");
            return ResponseEntity.badRequest()
                .body(SessionDocumentUploadResponse.error(file.getOriginalFilename(), e.getMessage()));

        } catch (IllegalStateException e) {
            long duration = System.currentTimeMillis() - startTime;
            log.warn("Document upload rejected ({}ms): {} - {}", duration, e.getClass().getSimpleName(), e.getMessage());
            log.info("########## DOCUMENT UPLOAD REQUEST REJECTED ##########");
            return ResponseEntity.badRequest()
                .body(SessionDocumentUploadResponse.error(file.getOriginalFilename(), e.getMessage()));

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Error uploading document ({}ms): {} - {}", duration, e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            log.info("########## DOCUMENT UPLOAD REQUEST FAILED (ERROR) ##########");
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

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        log.info("########## GET SESSION DOCUMENTS REQUEST ##########");
        log.info("Endpoint: GET /api/session/documents/{}", sessionId);
        log.info("Session ID: {}", userSessionId);

        List<SessionDocument> documents = ingestionService.getSessionDocuments(userSessionId, user.getId().toString());

        log.info("Found {} documents for session '{}'", documents.size(), sessionId);
        for (SessionDocument doc : documents) {
            log.debug("  - {} (ID: {}, status: {}, chunks: {})",
                doc.getOriginalFileName(), doc.getId(), doc.getStatus(), doc.getChunkCount());
        }

        List<SessionDocumentInfo> response = documents.stream()
            .map(SessionDocumentInfo::from)
            .collect(Collectors.toList());

        log.info("Returning {} document info records", response.size());
        log.info("########## GET SESSION DOCUMENTS COMPLETE ##########");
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

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        log.info("########## DELETE DOCUMENT REQUEST ##########");
        log.info("Endpoint: DELETE /api/session/documents/{}/{}", sessionId, documentId);
        log.info("Session ID: {}", userSessionId);
        log.info("Document ID: {}", documentId);

        long startTime = System.currentTimeMillis();

        try {
            ingestionService.deleteDocument(userSessionId, user.getId().toString(), documentId);
            cacheInvalidationService.invalidateDocumentCaches(documentId);
            long duration = System.currentTimeMillis() - startTime;
            log.info("Document deleted successfully in {}ms", duration);
            log.info("########## DELETE DOCUMENT COMPLETE ##########");
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Error deleting document ({}ms): {} - {}", duration, e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            log.info("########## DELETE DOCUMENT FAILED ##########");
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

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        log.info("########## CLEAR SESSION DOCUMENTS REQUEST ##########");
        log.info("Endpoint: DELETE /api/session/documents/{}", sessionId);
        log.info("Session ID: {}", userSessionId);

        long startTime = System.currentTimeMillis();

        try {
            ingestionService.clearSessionDocuments(userSessionId, user.getId().toString());
            long duration = System.currentTimeMillis() - startTime;
            log.info("Session documents cleared successfully in {}ms", duration);
            log.info("########## CLEAR SESSION DOCUMENTS COMPLETE ##########");
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Error clearing session documents ({}ms): {} - {}",
                duration, e.getClass().getSimpleName(), e.getMessage());
            log.error("Stack trace:", e);
            log.info("########## CLEAR SESSION DOCUMENTS FAILED ##########");
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/{documentId}/summary")
    public ResponseEntity<BilingualSummaryResponse> generateSummary(
            @PathVariable String documentId,
            @RequestParam(value = "sessionId") String sessionId,
            @RequestParam(value = "outputLanguage", defaultValue = "EN") LanguageCode outputLanguage) {

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        log.info("Summary request for document {} in {} (session {})", documentId, outputLanguage, userSessionId);

        try {
            BilingualSummaryResponse response = summaryService.generateSummary(
                userSessionId, user.getId().toString(), documentId, outputLanguage);
            queryMetricsService.recordBilingualSummary(outputLanguage.name());
            return ResponseEntity.ok(response);
        } catch (BilingualSummaryService.DocumentNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (BilingualSummaryService.DocumentNotReadyException e) {
            return ResponseEntity.status(409).build();
        }
    }

    @PostMapping("/{documentId}/risks")
    public ResponseEntity<RiskReportResponse> generateRiskReport(
            @PathVariable String documentId,
            @RequestParam(value = "sessionId") String sessionId,
            @RequestParam(value = "outputLanguage", defaultValue = "EN") LanguageCode outputLanguage) {

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        log.info("Risk report request for document {} in {} (session {})", documentId, outputLanguage, userSessionId);

        try {
            RiskReportResponse response = riskReportService.generateRiskReport(
                userSessionId, user.getId().toString(), documentId, outputLanguage);
            queryMetricsService.recordBilingualRisk(outputLanguage.name());
            return ResponseEntity.ok(response);
        } catch (BilingualSummaryService.DocumentNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (BilingualSummaryService.DocumentNotReadyException e) {
            return ResponseEntity.status(409).build();
        }
    }

    @PatchMapping("/{documentId}/classification")
    public ResponseEntity<DocumentClassification> overrideClassification(
            @PathVariable String documentId,
            @RequestParam(value = "sessionId") String sessionId,
            @RequestBody Map<String, String> body) {

        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), sessionId);

        String typeStr = body.get("documentType");
        if (typeStr == null || typeStr.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        DocumentType newType;
        try {
            newType = DocumentType.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }

        SessionDocument document = documentStore.getDocument(userSessionId, user.getId().toString(), documentId);
        if (document == null) {
            return ResponseEntity.notFound().build();
        }

        document.setUserOverrideType(newType);
        cacheInvalidationService.invalidateSummaryCaches(documentId);
        cacheInvalidationService.invalidateRiskCaches(documentId);

        DocumentClassification classification = DocumentClassification.of(
            document.getDetectedLanguage(), document.effectiveType(),
            document.getClassificationConfidence() != null ? document.getClassificationConfidence() : 0.0);

        log.info("Classification overridden for document {}: type={}", documentId, newType);
        return ResponseEntity.ok(classification);
    }
}

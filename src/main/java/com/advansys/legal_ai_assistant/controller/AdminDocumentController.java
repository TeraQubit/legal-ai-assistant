package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.BatchUploadResponse;
import com.advansys.legal_ai_assistant.dto.DocumentResponse;
import com.advansys.legal_ai_assistant.exception.DocumentNotFoundException;
import com.advansys.legal_ai_assistant.exception.UnsupportedDocumentTypeException;
import com.advansys.legal_ai_assistant.model.DocumentType;
import com.advansys.legal_ai_assistant.model.LegalDocument;
import com.advansys.legal_ai_assistant.service.DocumentIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/documents")
public class AdminDocumentController {

    private static final Logger log = LoggerFactory.getLogger(AdminDocumentController.class);

    private final DocumentIngestionService ingestionService;

    public AdminDocumentController(DocumentIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    // ============ View Endpoints ============

    @GetMapping
    public String listDocuments(Model model) {
        List<LegalDocument> documents = ingestionService.getAllDocuments();
        model.addAttribute("documents", documents);
        model.addAttribute("documentTypes", DocumentType.values());
        return "admin/documents";
    }

    @GetMapping("/{id}")
    public String viewDocument(@PathVariable String id, Model model) {
        try {
            LegalDocument document = ingestionService.getDocument(id);
            model.addAttribute("document", document);
            return "admin/document-detail";
        } catch (DocumentNotFoundException e) {
            return "redirect:/admin/documents";
        }
    }

    // ============ API Endpoints ============

    @PostMapping("/upload")
    @ResponseBody
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "documentType", required = false) String documentTypeStr) {

        log.info("Uploading document: {}", file.getOriginalFilename());

        try {
            DocumentType documentType = null;
            if (documentTypeStr != null && !documentTypeStr.isBlank()) {
                try {
                    documentType = DocumentType.valueOf(documentTypeStr);
                } catch (IllegalArgumentException e) {
                    documentType = DocumentType.OTHER;
                }
            }

            LegalDocument doc = ingestionService.ingestDocument(
                file, title, description, documentType);
            return ResponseEntity.ok(DocumentResponse.from(doc));
        } catch (UnsupportedDocumentTypeException e) {
            log.error("Unsupported document type: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Unsupported file type",
                "message", e.getMessage()
            ));
        } catch (Exception e) {
            log.error("Upload failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "error", "Upload failed",
                "message", e.getMessage()
            ));
        }
    }

    @PostMapping("/upload/batch")
    @ResponseBody
    public ResponseEntity<BatchUploadResponse> uploadMultipleDocuments(
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "documentType", required = false) String documentTypeStr) {

        log.info("Batch uploading {} documents", files.length);

        DocumentType documentType = null;
        if (documentTypeStr != null && !documentTypeStr.isBlank()) {
            try {
                documentType = DocumentType.valueOf(documentTypeStr);
            } catch (IllegalArgumentException e) {
                documentType = DocumentType.OTHER;
            }
        }

        List<DocumentResponse> successful = new ArrayList<>();
        List<BatchUploadResponse.FailedUpload> failed = new ArrayList<>();

        for (MultipartFile file : files) {
            try {
                LegalDocument doc = ingestionService.ingestDocument(file, null, null, documentType);
                successful.add(DocumentResponse.from(doc));
                log.info("Successfully uploaded: {}", file.getOriginalFilename());
            } catch (Exception e) {
                log.error("Failed to upload {}: {}", file.getOriginalFilename(), e.getMessage());
                failed.add(new BatchUploadResponse.FailedUpload(
                    file.getOriginalFilename(),
                    e.getMessage()
                ));
            }
        }

        BatchUploadResponse response = new BatchUploadResponse(
            files.length,
            successful.size(),
            failed.size(),
            successful,
            failed
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/list")
    @ResponseBody
    public ResponseEntity<List<DocumentResponse>> listDocumentsApi() {
        List<DocumentResponse> documents = ingestionService.getAllDocuments()
            .stream()
            .map(DocumentResponse::from)
            .toList();
        return ResponseEntity.ok(documents);
    }

    @GetMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<?> getDocumentApi(@PathVariable String id) {
        try {
            LegalDocument doc = ingestionService.getDocument(id);
            return ResponseEntity.ok(DocumentResponse.from(doc));
        } catch (DocumentNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<?> deleteDocument(@PathVariable String id) {
        log.info("Deleting document: {}", id);
        try {
            ingestionService.deleteDocument(id);
            return ResponseEntity.ok(Map.of("message", "Document deleted successfully"));
        } catch (DocumentNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            log.error("Delete failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.of(
                "error", "Delete failed",
                "message", e.getMessage()
            ));
        }
    }
}

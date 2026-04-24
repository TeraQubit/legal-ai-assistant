package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;

public record SessionDocumentUploadResponse(
    String documentId,
    String fileName,
    ProcessingStatus status,
    int chunkCount,
    String message,
    DocumentClassification classification,
    Double ocrConfidence
) {
    public static SessionDocumentUploadResponse success(SessionDocument doc) {
        DocumentClassification classification = null;
        if (doc.getDetectedLanguage() != null || doc.getDetectedType() != null) {
            classification = DocumentClassification.of(
                doc.getDetectedLanguage(),
                doc.effectiveType(),
                doc.getClassificationConfidence() != null ? doc.getClassificationConfidence() : 0.0
            );
        }
        return new SessionDocumentUploadResponse(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getStatus(),
            doc.getChunkCount(),
            "Document processed successfully",
            classification,
            doc.getOcrConfidence()
        );
    }

    public static SessionDocumentUploadResponse processing(SessionDocument doc) {
        return new SessionDocumentUploadResponse(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getStatus(),
            0,
            "Document is being processed",
            null,
            null
        );
    }

    public static SessionDocumentUploadResponse error(String fileName, String errorMessage) {
        return new SessionDocumentUploadResponse(
            null,
            fileName,
            ProcessingStatus.FAILED,
            0,
            errorMessage,
            null,
            null
        );
    }
}

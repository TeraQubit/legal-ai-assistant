package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;

/**
 * Response DTO for session document upload operations.
 */
public record SessionDocumentUploadResponse(
    String documentId,
    String fileName,
    ProcessingStatus status,
    int chunkCount,
    String message
) {
    public static SessionDocumentUploadResponse success(SessionDocument doc) {
        return new SessionDocumentUploadResponse(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getStatus(),
            doc.getChunkCount(),
            "Document processed successfully"
        );
    }

    public static SessionDocumentUploadResponse processing(SessionDocument doc) {
        return new SessionDocumentUploadResponse(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getStatus(),
            0,
            "Document is being processed"
        );
    }

    public static SessionDocumentUploadResponse error(String fileName, String errorMessage) {
        return new SessionDocumentUploadResponse(
            null,
            fileName,
            ProcessingStatus.FAILED,
            0,
            errorMessage
        );
    }
}

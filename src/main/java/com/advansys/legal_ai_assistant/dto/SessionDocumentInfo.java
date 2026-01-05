package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.model.ProcessingStatus;
import com.advansys.legal_ai_assistant.model.SessionDocument;

import java.time.LocalDateTime;

/**
 * DTO for session document information (listing).
 */
public record SessionDocumentInfo(
    String documentId,
    String fileName,
    long fileSize,
    String contentType,
    ProcessingStatus status,
    int chunkCount,
    LocalDateTime uploadedAt
) {
    public static SessionDocumentInfo from(SessionDocument doc) {
        return new SessionDocumentInfo(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getFileSize(),
            doc.getContentType(),
            doc.getStatus(),
            doc.getChunkCount(),
            doc.getUploadedAt()
        );
    }
}

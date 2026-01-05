package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.model.DocumentType;
import com.advansys.legal_ai_assistant.model.LegalDocument;
import com.advansys.legal_ai_assistant.model.ProcessingStatus;

import java.time.LocalDateTime;

public record DocumentResponse(
    String id,
    String fileName,
    String title,
    DocumentType documentType,
    ProcessingStatus status,
    Integer chunkCount,
    Long fileSize,
    LocalDateTime uploadedAt,
    LocalDateTime processedAt,
    String errorMessage
) {
    public static DocumentResponse from(LegalDocument doc) {
        return new DocumentResponse(
            doc.getId(),
            doc.getOriginalFileName(),
            doc.getTitle(),
            doc.getDocumentType(),
            doc.getStatus(),
            doc.getChunkCount(),
            doc.getFileSize(),
            doc.getUploadedAt(),
            doc.getProcessedAt(),
            doc.getErrorMessage()
        );
    }
}

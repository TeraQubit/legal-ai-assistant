package com.advansys.legal_ai_assistant.dto;

import java.util.List;

public record BatchUploadResponse(
    int totalFiles,
    int successCount,
    int failedCount,
    List<DocumentResponse> successful,
    List<FailedUpload> failed
) {
    public record FailedUpload(
        String fileName,
        String error
    ) {}
}

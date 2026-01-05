package com.advansys.legal_ai_assistant.dto;

import com.advansys.legal_ai_assistant.model.DocumentType;

public record DocumentUploadRequest(
    String title,
    String description,
    DocumentType documentType
) {}

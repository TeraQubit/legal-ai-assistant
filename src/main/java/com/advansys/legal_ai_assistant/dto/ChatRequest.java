package com.advansys.legal_ai_assistant.dto;

public record ChatRequest(
    String message,
    String sessionId,
    String outputLanguage
) {
}
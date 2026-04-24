package com.advansys.legal_ai_assistant.dto;

public record RiskFinding(
    String id,
    Severity severity,
    String category,
    String title,
    String quotedSourcePassage,
    String sourceLocation,
    String explanation,
    String mitigation
) {
}

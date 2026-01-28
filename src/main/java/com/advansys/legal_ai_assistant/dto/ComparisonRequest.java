package com.advansys.legal_ai_assistant.dto;

/**
 * Request for contract comparison.
 */
public record ComparisonRequest(
    String documentAId,
    String documentBId
) {
}

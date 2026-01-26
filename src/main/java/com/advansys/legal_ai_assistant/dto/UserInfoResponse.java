package com.advansys.legal_ai_assistant.dto;

public record UserInfoResponse(
    String id,
    String username,
    String lastLoginAt
) {
}

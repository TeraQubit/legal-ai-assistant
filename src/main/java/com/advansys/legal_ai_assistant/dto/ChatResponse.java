package com.advansys.legal_ai_assistant.dto;

public record ChatResponse(
    String content,
    String agentType,
    boolean success,
    String error
) {
    public static ChatResponse success(String content, String agentType) {
        return new ChatResponse(content, agentType, true, null);
    }

    public static ChatResponse error(String error) {
        return new ChatResponse(null, null, false, error);
    }
}
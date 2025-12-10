package com.advansys.legal_ai_assistant.agent;

import java.time.Instant;
import java.util.Map;

public record AgentResponse(
    String content,
    AgentType agentType,
    boolean success,
    String errorMessage,
    Map<String, Object> metadata,
    Instant timestamp
) {
    public static AgentResponse success(String content, AgentType agentType) {
        return new AgentResponse(content, agentType, true, null, Map.of(), Instant.now());
    }

    public static AgentResponse success(String content, AgentType agentType, Map<String, Object> metadata) {
        return new AgentResponse(content, agentType, true, null, metadata, Instant.now());
    }

    public static AgentResponse error(String errorMessage, AgentType agentType) {
        return new AgentResponse(null, agentType, false, errorMessage, Map.of(), Instant.now());
    }
}
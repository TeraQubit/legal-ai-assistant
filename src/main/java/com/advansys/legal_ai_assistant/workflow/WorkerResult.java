package com.advansys.legal_ai_assistant.workflow;

import com.advansys.legal_ai_assistant.agent.AgentType;

public record WorkerResult(
    AgentType agentType,
    String taskDescription,
    String result,
    boolean success,
    String errorMessage
) {
    public static WorkerResult success(AgentType agentType, String taskDescription, String result) {
        return new WorkerResult(agentType, taskDescription, result, true, null);
    }

    public static WorkerResult failure(AgentType agentType, String taskDescription, String errorMessage) {
        return new WorkerResult(agentType, taskDescription, null, false, errorMessage);
    }
}
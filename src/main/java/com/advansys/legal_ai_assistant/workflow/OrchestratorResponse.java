package com.advansys.legal_ai_assistant.workflow;

import com.advansys.legal_ai_assistant.agent.AgentType;

import java.util.List;

public record OrchestratorResponse(
    String analysis,
    List<SubTask> subTasks
) {
    public record SubTask(
        AgentType agentType,
        String taskDescription,
        int priority
    ) {}
}
package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.agent.AgentResponse;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.agent.LegalAgent;
import com.advansys.legal_ai_assistant.workflow.OrchestratorWorkersWorkflow;
import com.advansys.legal_ai_assistant.workflow.RoutingWorkflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AgentOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestratorService.class);

    private final RoutingWorkflow routingWorkflow;
    private final OrchestratorWorkersWorkflow orchestratorWorkflow;
    private final Map<AgentType, LegalAgent> agents;
    private final ChatMemory chatMemory;
    private final LegalFieldValidator legalFieldValidator;

    public AgentOrchestratorService(
            RoutingWorkflow routingWorkflow,
            OrchestratorWorkersWorkflow orchestratorWorkflow,
            List<LegalAgent> agentList,
            ChatMemory chatMemory,
            LegalFieldValidator legalFieldValidator) {
        this.routingWorkflow = routingWorkflow;
        this.orchestratorWorkflow = orchestratorWorkflow;
        this.chatMemory = chatMemory;
        this.legalFieldValidator = legalFieldValidator;

        this.agents = agentList.stream()
            .collect(Collectors.toMap(LegalAgent::getAgentType, agent -> agent));

        log.info("AgentOrchestratorService initialized with {} agents", agents.size());
    }

    public AgentResponse processRequest(String sessionId, String userInput) {
        log.info("Processing request for session {}: {}", sessionId, truncate(userInput, 100));

        // Validate if the question is legal-related
        if (!legalFieldValidator.isLegalQuestion(userInput)) {
            log.info("Non-legal question detected, rejecting request");
            String rejectionMessage = legalFieldValidator.getNonLegalResponseMessage();
            return AgentResponse.error(rejectionMessage, AgentType.GENERAL_LEGAL);
        }

        // Save user message to memory
        chatMemory.add(sessionId, List.of(new UserMessage(userInput)));

        // Get conversation history
        List<Message> history = chatMemory.get(sessionId);

        try {
            // Check if this is a complex query requiring multiple agents
            if (routingWorkflow.isComplexQuery(userInput)) {
                log.info("Complex query detected - using orchestrator workflow");
                String response = orchestratorWorkflow.process(userInput);

                // Save assistant response to memory
                chatMemory.add(sessionId, List.of(new AssistantMessage(response)));

                return AgentResponse.success(response, AgentType.ORCHESTRATOR, Map.of(
                    "workflow", "orchestrator-workers",
                    "sessionId", sessionId
                ));
            }

            // Simple query - route to single agent
            AgentType targetAgent = routingWorkflow.route(userInput);
            log.info("Routing to: {}", targetAgent.getDisplayName());

            LegalAgent agent = agents.get(targetAgent);
            if (agent == null) {
                agent = agents.get(AgentType.GENERAL_LEGAL);
            }

            // Process with selected agent (exclude current message from history)
            List<Message> historyWithoutCurrent = history.subList(0, Math.max(0, history.size() - 1));
            AgentResponse response = agent.process(userInput, historyWithoutCurrent);

            // Save assistant response to memory
            if (response.success()) {
                chatMemory.add(sessionId, List.of(new AssistantMessage(response.content())));
            }

            return response;

        } catch (Exception e) {
            log.error("Error processing request: {}", e.getMessage(), e);
            return AgentResponse.error("Failed to process request: " + e.getMessage(), AgentType.GENERAL_LEGAL);
        }
    }

    public Flux<String> streamRequest(String sessionId, String userInput) {
        log.info("Streaming request for session {}: {}", sessionId, truncate(userInput, 100));

        // Validate if the question is legal-related
        if (!legalFieldValidator.isLegalQuestion(userInput)) {
            log.info("Non-legal question detected, rejecting streaming request");
            String rejectionMessage = legalFieldValidator.getNonLegalResponseMessage();
            return Flux.just(rejectionMessage);
        }

        // Save user message to memory
        chatMemory.add(sessionId, List.of(new UserMessage(userInput)));

        // Get conversation history
        List<Message> history = chatMemory.get(sessionId);

        // For streaming, always use simple routing (complex tasks don't stream well)
        AgentType targetAgent = routingWorkflow.route(userInput);
        log.info("Streaming via: {}", targetAgent.getDisplayName());

        LegalAgent agent = agents.get(targetAgent);
        if (agent == null) {
            agent = agents.get(AgentType.GENERAL_LEGAL);
        }

        // Process with selected agent
        List<Message> historyWithoutCurrent = history.subList(0, Math.max(0, history.size() - 1));

        StringBuilder responseBuilder = new StringBuilder();
        final AgentType finalAgentType = agent.getAgentType();

        return agent.processStream(userInput, historyWithoutCurrent)
            .doOnNext(chunk -> {
                if (chunk != null) {
                    responseBuilder.append(chunk);
                }
            })
            .doOnComplete(() -> {
                String finalResponse = responseBuilder.toString();
                log.info("Stream complete for session {}. Agent: {}, Length: {}",
                    sessionId, finalAgentType, finalResponse.length());
                chatMemory.add(sessionId, List.of(new AssistantMessage(finalResponse)));
            })
            .doOnError(e -> log.error("Stream error for session {}: {}", sessionId, e.getMessage()));
    }

    public AgentType getRouteForQuery(String userInput) {
        return routingWorkflow.route(userInput);
    }

    public boolean isComplexQuery(String userInput) {
        return routingWorkflow.isComplexQuery(userInput);
    }

    public void clearSession(String sessionId) {
        log.info("Clearing session: {}", sessionId);
        chatMemory.clear(sessionId);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
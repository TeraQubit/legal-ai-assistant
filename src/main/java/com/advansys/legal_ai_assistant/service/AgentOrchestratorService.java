package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.agent.AgentResponse;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.agent.LegalAgent;
import com.advansys.legal_ai_assistant.cache.CachedAgentService;
import com.advansys.legal_ai_assistant.memory.MemoryManager;
import com.advansys.legal_ai_assistant.memory.UnifiedContext;
import com.advansys.legal_ai_assistant.workflow.OrchestratorWorkersWorkflow;
import com.advansys.legal_ai_assistant.workflow.RoutingWorkflow;
import com.advansys.legal_ai_assistant.util.SessionIdUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AgentOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestratorService.class);

    private final RoutingWorkflow routingWorkflow;
    private final OrchestratorWorkersWorkflow orchestratorWorkflow;
    private final Map<AgentType, LegalAgent> agents;
    private final ChatMemory chatMemory;
    private final MemoryManager memoryManager;
    private final CachedAgentService cachedAgentService;

    public AgentOrchestratorService(
            RoutingWorkflow routingWorkflow,
            OrchestratorWorkersWorkflow orchestratorWorkflow,
            List<LegalAgent> agentList,
            ChatMemory chatMemory,
            MemoryManager memoryManager,
            CachedAgentService cachedAgentService) {
        this.routingWorkflow = routingWorkflow;
        this.orchestratorWorkflow = orchestratorWorkflow;
        this.chatMemory = chatMemory;
        this.memoryManager = memoryManager;
        this.cachedAgentService = cachedAgentService;

        this.agents = agentList.stream()
            .collect(Collectors.toMap(LegalAgent::getAgentType, agent -> agent));

        log.info("AgentOrchestratorService initialized with {} agents and MemoryManager", agents.size());
    }

    public AgentResponse processRequest(String sessionId, String userInput) {
        if (routingWorkflow.isComplexQuery(userInput)) {
            return processRequestInternal(sessionId, userInput);
        }
        return cachedAgentService.getOrCompute(userInput, () -> processRequestInternal(sessionId, userInput));
    }

    private AgentResponse processRequestInternal(String sessionId, String userInput) {
        log.info("Processing request for session {}: {}", sessionId, truncate(userInput, 100));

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

            // Build unified context using the new memory system
            List<Message> messagesWithContext = buildContextualMessages(
                sessionId, userInput, historyWithoutCurrent);

            AgentResponse response = agent.process(userInput, messagesWithContext);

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

    public AgentResponse processRequest(String sessionId, UUID userId, String userInput) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return processRequest(userSessionId, userInput);
    }

    public Flux<String> streamRequest(String sessionId, String userInput) {
        log.info("[ORCHESTRATOR] ===== STREAM REQUEST START =====");
        log.info("[ORCHESTRATOR] Session: {}, Input: {}", sessionId, truncate(userInput, 100));

        // Save user message to memory
        chatMemory.add(sessionId, List.of(new UserMessage(userInput)));

        // Get conversation history
        List<Message> history = chatMemory.get(sessionId);
        log.info("[ORCHESTRATOR] Retrieved {} messages from history", history.size());

        // For streaming, always use simple routing (complex tasks don't stream well)
        AgentType targetAgent = routingWorkflow.route(userInput);
        log.info("[ORCHESTRATOR] Routing to agent: {}", targetAgent.getDisplayName());

        LegalAgent agent = agents.get(targetAgent);
        if (agent == null) {
            log.warn("[ORCHESTRATOR] Target agent not found, falling back to GENERAL_LEGAL");
            agent = agents.get(AgentType.GENERAL_LEGAL);
        }

        // Process with selected agent
        List<Message> historyWithoutCurrent = history.subList(0, Math.max(0, history.size() - 1));

        // Build unified context using the new memory system
        List<Message> messagesWithContext = buildContextualMessages(
            sessionId, userInput, historyWithoutCurrent);

        log.info("[ORCHESTRATOR] Context messages built. Total messages: {}", messagesWithContext.size());

        StringBuilder responseBuilder = new StringBuilder();
        final AgentType finalAgentType = agent.getAgentType();

        return agent.processStream(userInput, messagesWithContext)
            .doOnSubscribe(s -> log.info("[ORCHESTRATOR] ===== AGENT STREAM SUBSCRIBED for session: {} =====", sessionId))
            .doOnNext(chunk -> {
                log.info("[ORCHESTRATOR] Chunk received - Length: {}, Content: [{}]",
                    chunk != null ? chunk.length() : 0, chunk);
                if (chunk != null) {
                    responseBuilder.append(chunk);
                }
            })
            .doOnComplete(() -> {
                String finalResponse = responseBuilder.toString();
                log.info("[ORCHESTRATOR] ===== STREAM COMPLETE =====");
                log.info("[ORCHESTRATOR] Session: {}, Agent: {}, Total Response Length: {}",
                    sessionId, finalAgentType, finalResponse.length());
                log.info("[ORCHESTRATOR] Final Response: {}", finalResponse);
                chatMemory.add(sessionId, List.of(new AssistantMessage(finalResponse)));
            })
            .doOnError(e -> {
                log.error("[ORCHESTRATOR] ===== STREAM ERROR =====");
                log.error("[ORCHESTRATOR] Session: {}", sessionId);
                log.error("[ORCHESTRATOR] Error type: {}", e.getClass().getName());
                log.error("[ORCHESTRATOR] Error message: {}", e.getMessage());
                log.error("[ORCHESTRATOR] Full stack trace: ", e);
            });
    }

    public Flux<String> streamRequest(String sessionId, UUID userId, String userInput) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return streamRequest(userSessionId, userInput);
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
        memoryManager.clearSession(sessionId);
    }

    public void clearSession(String sessionId, UUID userId) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        clearSession(userSessionId);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    /**
     * Builds contextual messages using the unified memory system.
     * Retrieves and combines context from all memory types:
     * - Session documents (user uploads)
     * - Episodic memory (conversation summaries)
     * - Long-term memory (knowledge base)
     */
    private List<Message> buildContextualMessages(
            String sessionId, String userInput, List<Message> history) {

        // Get unified context from all memory types
        UnifiedContext unifiedContext = memoryManager.getUnifiedContext(sessionId, userInput, history);

        if (unifiedContext.isEmpty()) {
            log.debug("No additional context found for session '{}'", sessionId);
            return history;
        }

        log.info("Building contextual messages for session '{}': {} contexts, {} tokens",
            sessionId, unifiedContext.getContexts().size(), unifiedContext.getTotalTokensUsed());

        // Build system messages from context
        List<Message> contextMessages = memoryManager.buildContextMessages(unifiedContext);

        // Create a new list with context injected before conversation history
        List<Message> messagesWithContext = new ArrayList<>(contextMessages.size() + history.size());
        messagesWithContext.addAll(contextMessages);
        messagesWithContext.addAll(history);

        return messagesWithContext;
    }
}
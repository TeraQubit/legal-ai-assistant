package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.agent.AgentResponse;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.agent.LegalAgent;
import com.advansys.legal_ai_assistant.cache.CachedAgentService;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.memory.MemoryManager;
import com.advansys.legal_ai_assistant.memory.UnifiedContext;
import com.advansys.legal_ai_assistant.workflow.OrchestratorWorkersWorkflow;
import com.advansys.legal_ai_assistant.workflow.RoutingWorkflow;
import com.advansys.legal_ai_assistant.workflow.ScopeResult;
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
            // Scope check: reject queries outside business/employment focus
            // Skip scope check for risk-related queries — risk analysis is always in-scope
            if (!containsRiskKeywords(userInput)) {
                ScopeResult scopeResult = routingWorkflow.checkScope(userInput);
                if (!scopeResult.inScope() && !isLikelyFollowUp(history)) {
                    String declineMessage = buildDeclineMessage(scopeResult);
                    chatMemory.add(sessionId, List.of(new AssistantMessage(declineMessage)));
                    return AgentResponse.success(declineMessage, AgentType.GENERAL_LEGAL,
                        Map.of("scopeFiltered", "true"));
                }
            }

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

        // Scope check: reject queries outside business/employment focus
        // Skip scope check for risk-related queries — risk analysis is always in-scope
        if (!containsRiskKeywords(userInput)) {
            ScopeResult scopeResult = routingWorkflow.checkScope(userInput);
            if (!scopeResult.inScope() && !isLikelyFollowUp(history)) {
                String declineMessage = buildDeclineMessage(scopeResult);
                chatMemory.add(sessionId, List.of(new AssistantMessage(declineMessage)));
                return Flux.just(declineMessage);
            }
        }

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

    public Flux<String> streamRequest(String sessionId, String userInput, LanguageCode outputLanguage) {
        if (outputLanguage == null) {
            return streamRequest(sessionId, userInput);
        }

        log.info("[ORCHESTRATOR] ===== BILINGUAL STREAM REQUEST START (lang={}) =====", outputLanguage);
        log.info("[ORCHESTRATOR] Session: {}, Input: {}", sessionId, truncate(userInput, 100));

        chatMemory.add(sessionId, List.of(new UserMessage(userInput)));
        List<Message> history = chatMemory.get(sessionId);

        if (!containsRiskKeywords(userInput)) {
            ScopeResult scopeResult = routingWorkflow.checkScope(userInput);
            if (!scopeResult.inScope() && !isLikelyFollowUp(history)) {
                String declineMessage = buildDeclineMessage(scopeResult, outputLanguage);
                chatMemory.add(sessionId, List.of(new AssistantMessage(declineMessage)));
                return Flux.just(declineMessage);
            }
        }

        AgentType targetAgent = routingWorkflow.route(userInput);
        log.info("[ORCHESTRATOR] Routing to agent: {}", targetAgent.getDisplayName());

        LegalAgent agent = agents.get(targetAgent);
        if (agent == null) {
            agent = agents.get(AgentType.GENERAL_LEGAL);
        }

        List<Message> historyWithoutCurrent = history.subList(0, Math.max(0, history.size() - 1));
        List<Message> messagesWithContext = buildContextualMessages(sessionId, userInput, historyWithoutCurrent);

        StringBuilder responseBuilder = new StringBuilder();
        final AgentType finalAgentType = agent.getAgentType();

        return agent.processStream(userInput, messagesWithContext, outputLanguage)
            .doOnSubscribe(s -> log.info("[ORCHESTRATOR] ===== AGENT STREAM SUBSCRIBED for session: {} =====", sessionId))
            .doOnNext(chunk -> {
                if (chunk != null) responseBuilder.append(chunk);
            })
            .doOnComplete(() -> {
                String finalResponse = postProcessBidi(responseBuilder.toString(), outputLanguage);
                chatMemory.add(sessionId, List.of(new AssistantMessage(finalResponse)));
            })
            .doOnError(e -> log.error("[ORCHESTRATOR] Stream error for session {}: {}", sessionId, e.getMessage(), e));
    }

    /**
     * Post-processes Arabic responses to wrap English source quotes in bdi tags.
     */
    private String postProcessBidi(String text, LanguageCode outputLanguage) {
        if (outputLanguage != LanguageCode.AR || text == null) {
            return text;
        }
        // Wrap English quoted passages (inside > blockquotes) in <bdi> for correct bidi
        return text.replaceAll("(?m)^(> )(.+)$", "$1<bdi>$2</bdi>");
    }

    private String buildDeclineMessage(ScopeResult scopeResult, LanguageCode outputLanguage) {
        if (outputLanguage == LanguageCode.AR) {
            String topicSection = (scopeResult.topicHint() != null && !scopeResult.topicHint().isBlank())
                ? "للأسئلة المتعلقة بـ **" + scopeResult.topicHint() + "**، أنصح باستشارة محامٍ متخصص.\n\n"
                : "أنصح باستشارة محامٍ متخصص يمكنه تقديم التوجيه المناسب.\n\n";
            return "أقدر سؤالك، لكنه خارج نطاق تخصصي الحالي. "
                + "أنا متخصص في المواضيع القانونية المتعلقة بـ **الأعمال** و**التوظيف**.\n\n"
                + topicSection
                + "إذا كانت لديك أسئلة حول تأسيس الشركات أو العقود أو حقوق العمال أو قانون العمل، يسعدني المساعدة!";
        }
        return buildDeclineMessage(scopeResult);
    }

    public Flux<String> streamRequest(String sessionId, UUID userId, String userInput) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return streamRequest(userSessionId, userInput);
    }

    public Flux<String> streamRequest(String sessionId, UUID userId, String userInput, LanguageCode outputLanguage) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return streamRequest(userSessionId, userInput, outputLanguage);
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
     * Builds a polite decline message for queries outside the business/employment scope.
     * Dynamically inserts the detected topic hint when available.
     */
    private String buildDeclineMessage(ScopeResult scopeResult) {
        String topicSection = (scopeResult.topicHint() != null && !scopeResult.topicHint().isBlank())
            ? "For questions about **" + scopeResult.topicHint() + "**, I'd recommend consulting a "
              + "specialized attorney or legal professional who can provide guidance.\n\n"
            : "I'd recommend consulting a specialized attorney or legal professional who can provide "
              + "guidance for your specific situation.\n\n";

        return "I appreciate your question, but it falls outside my current area of focus. "
            + "I specialize in **business** and **employment** legal topics.\n\n"
            + topicSection
            + "If you have any questions about business formation, contracts, workplace rights, "
            + "or employment law, I'm here to help!";
    }

    /**
     * Heuristic to detect whether the current query is likely a follow-up to an ongoing
     * in-scope conversation. This prevents false-positive scope rejections for contextual
     * follow-ups that lack explicit business/employment keywords (e.g., "What about taxes
     * for that?" after asking about LLC formation).
     *
     * <p>Strategy: check if the most recent assistant response was a substantive answer
     * (not a decline message). If the previous exchange was in-scope and answered, the
     * current query is likely a follow-up to that topic.
     *
     * @param history conversation history including the current user message
     */
    private boolean containsRiskKeywords(String userInput) {
        if (userInput == null) return false;
        String lower = userInput.toLowerCase();
        return lower.contains("risk") || lower.contains("red flag");
    }

    private boolean isLikelyFollowUp(List<Message> history) {
        if (history == null || history.size() < 3) {
            return false;
        }
        // Find the most recent assistant message (searching backwards, skipping the
        // current user message which is at the end)
        for (int i = history.size() - 2; i >= 0; i--) {
            Message msg = history.get(i);
            if (msg instanceof AssistantMessage) {
                // If the last assistant response was a scope-decline, the conversation
                // is NOT in an in-scope flow — don't treat the next query as a follow-up
                String text = msg.getText();
                return text != null
                    && !text.contains("falls outside my current area of focus");
            }
        }
        return false;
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
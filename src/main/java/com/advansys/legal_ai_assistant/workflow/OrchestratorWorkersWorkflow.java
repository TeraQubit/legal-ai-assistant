package com.advansys.legal_ai_assistant.workflow;

import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.agent.LegalAgent;
import com.advansys.legal_ai_assistant.prompt.ResponseFormatInstructions;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Component
public class OrchestratorWorkersWorkflow {

    private static final Logger log = LoggerFactory.getLogger(OrchestratorWorkersWorkflow.class);

    private final ChatModel chatModel;
    private final Map<AgentType, LegalAgent> agents;
    private final ObjectMapper objectMapper;
    private final ExecutorService executorService;

    private static final String ORCHESTRATOR_PROMPT = """
        You are an orchestrator for a Legal AI Assistant. Analyze the user's complex legal request
        and break it down into subtasks that can be handled by specialized agents.

        Available specialized agents:
        - LEGAL_RESEARCH: Searches case law, statutes, regulations, and legal precedents
        - CONTRACT_ANALYSIS: Reviews and analyzes contracts, identifies risks and issues
        - DOCUMENT_DRAFTING: Drafts legal documents, letters, and agreements
        - GENERAL_LEGAL: Handles general legal questions and explanations

        Your response MUST be valid JSON in this exact format:
        {
            "analysis": "Brief analysis of the request and approach",
            "subTasks": [
                {
                    "agentType": "AGENT_TYPE_HERE",
                    "taskDescription": "Specific task for this agent",
                    "priority": 1
                }
            ]
        }

        Rules:
        1. Break complex requests into 2-4 focused subtasks
        2. Assign each subtask to the most appropriate agent
        3. Priority 1 is highest, tasks with same priority run in parallel
        4. Make task descriptions specific and actionable
        5. Ensure the combined results will fully address the user's request

        Respond with ONLY the JSON, no additional text.
        """;

    private static final String SYNTHESIZER_PROMPT = """
        You are a synthesizer for a Legal AI Assistant. Your job is to combine the results
        from multiple specialized agents into a coherent, comprehensive response.

        Original user request: %s

        Results from specialized agents:
        %s

        Instructions:
        1. Combine all agent results into a unified, well-organized response
        2. Eliminate redundancy while preserving all important information
        3. Organize the content logically with clear sections
        4. Ensure the response fully addresses the original request
        5. Add appropriate transitions between different sections
        6. Include a brief summary at the end if the response is long
        7. Maintain professional legal language throughout

        Provide the synthesized response:
        """;

    public OrchestratorWorkersWorkflow(ChatModel chatModel, List<LegalAgent> agentList) {
        this.chatModel = chatModel;
        this.objectMapper = new ObjectMapper();
        this.executorService = Executors.newFixedThreadPool(4);

        this.agents = agentList.stream()
            .collect(Collectors.toMap(LegalAgent::getAgentType, agent -> agent));

        log.info("OrchestratorWorkersWorkflow initialized with {} agents", agents.size());
    }

    public String process(String userRequest) {
        log.info("Processing complex request: {}", truncate(userRequest, 100));

        // Step 1: Orchestrator analyzes and creates subtasks
        OrchestratorResponse orchestratorResponse = analyzeAndDecompose(userRequest);
        log.info("Orchestrator created {} subtasks", orchestratorResponse.subTasks().size());

        // Step 2: Execute subtasks (parallel where possible)
        List<WorkerResult> workerResults = executeSubTasks(orchestratorResponse.subTasks());
        log.info("Completed {} worker tasks", workerResults.size());

        // Step 3: Synthesize results
        String synthesizedResponse = synthesizeResults(userRequest, workerResults);
        log.info("Synthesis complete. Response length: {}", synthesizedResponse.length());

        return synthesizedResponse;
    }

    private OrchestratorResponse analyzeAndDecompose(String userRequest) {
        log.debug("Orchestrator analyzing request...");

        Prompt prompt = new Prompt(List.of(
            new SystemMessage(ORCHESTRATOR_PROMPT),
            new UserMessage(userRequest)
        ));

        String response = chatModel.call(prompt)
            .getResult()
            .getOutput()
            .getText()
            .trim();

        log.debug("Orchestrator response: {}", response);

        return parseOrchestratorResponse(response);
    }

    private OrchestratorResponse parseOrchestratorResponse(String jsonResponse) {
        try {
            // Clean up response - remove markdown code blocks if present
            String cleaned = jsonResponse
                .replaceAll("```json\\s*", "")
                .replaceAll("```\\s*", "")
                .trim();

            JsonNode root = objectMapper.readTree(cleaned);

            String analysis = root.path("analysis").asText("Task analysis");
            List<OrchestratorResponse.SubTask> subTasks = new ArrayList<>();

            JsonNode tasksNode = root.path("subTasks");
            if (tasksNode.isArray()) {
                for (JsonNode taskNode : tasksNode) {
                    String agentTypeStr = taskNode.path("agentType").asText();
                    String taskDescription = taskNode.path("taskDescription").asText();
                    int priority = taskNode.path("priority").asInt(1);

                    AgentType agentType = parseAgentType(agentTypeStr);
                    subTasks.add(new OrchestratorResponse.SubTask(agentType, taskDescription, priority));
                }
            }

            if (subTasks.isEmpty()) {
                subTasks.add(new OrchestratorResponse.SubTask(
                    AgentType.GENERAL_LEGAL,
                    "Handle the general legal inquiry",
                    1
                ));
            }

            return new OrchestratorResponse(analysis, subTasks);

        } catch (JsonProcessingException e) {
            log.error("Failed to parse orchestrator response: {}", e.getMessage());
            return new OrchestratorResponse(
                "Direct processing",
                List.of(new OrchestratorResponse.SubTask(
                    AgentType.GENERAL_LEGAL,
                    "Process the user's request",
                    1
                ))
            );
        }
    }

    private AgentType parseAgentType(String typeStr) {
        String cleaned = typeStr.toUpperCase().replaceAll("[^A-Z_]", "");
        for (AgentType type : AgentType.values()) {
            if (cleaned.contains(type.name()) || type.name().contains(cleaned)) {
                return type;
            }
        }
        return AgentType.GENERAL_LEGAL;
    }

    private List<WorkerResult> executeSubTasks(List<OrchestratorResponse.SubTask> subTasks) {
        // Group tasks by priority
        Map<Integer, List<OrchestratorResponse.SubTask>> tasksByPriority = subTasks.stream()
            .collect(Collectors.groupingBy(OrchestratorResponse.SubTask::priority));

        List<WorkerResult> allResults = new ArrayList<>();

        // Execute tasks priority by priority
        List<Integer> priorities = tasksByPriority.keySet().stream()
            .sorted()
            .toList();

        for (Integer priority : priorities) {
            List<OrchestratorResponse.SubTask> tasksAtPriority = tasksByPriority.get(priority);
            log.debug("Executing {} tasks at priority {}", tasksAtPriority.size(), priority);

            // Execute tasks at same priority in parallel
            List<CompletableFuture<WorkerResult>> futures = tasksAtPriority.stream()
                .map(task -> CompletableFuture.supplyAsync(() -> executeTask(task), executorService))
                .toList();

            // Wait for all tasks at this priority to complete
            List<WorkerResult> results = futures.stream()
                .map(CompletableFuture::join)
                .toList();

            allResults.addAll(results);
        }

        return allResults;
    }

    private WorkerResult executeTask(OrchestratorResponse.SubTask subTask) {
        log.info("Worker executing: [{}] {}", subTask.agentType(), truncate(subTask.taskDescription(), 50));

        LegalAgent agent = agents.get(subTask.agentType());
        if (agent == null) {
            agent = agents.get(AgentType.GENERAL_LEGAL);
        }

        try {
            var response = agent.process(subTask.taskDescription(), List.of());
            if (response.success()) {
                return WorkerResult.success(subTask.agentType(), subTask.taskDescription(), response.content());
            } else {
                return WorkerResult.failure(subTask.agentType(), subTask.taskDescription(), response.errorMessage());
            }
        } catch (Exception e) {
            log.error("Worker task failed: {}", e.getMessage(), e);
            return WorkerResult.failure(subTask.agentType(), subTask.taskDescription(), e.getMessage());
        }
    }

    private String synthesizeResults(String userRequest, List<WorkerResult> results) {
        log.debug("Synthesizing {} results", results.size());

        StringBuilder resultsText = new StringBuilder();
        for (WorkerResult result : results) {
            resultsText.append("\n--- ")
                .append(result.agentType().getDisplayName())
                .append(" ---\n");
            resultsText.append("Task: ").append(result.taskDescription()).append("\n");
            if (result.success()) {
                resultsText.append("Result:\n").append(result.result()).append("\n");
            } else {
                resultsText.append("Error: ").append(result.errorMessage()).append("\n");
            }
        }

        String synthesizerPrompt = SYNTHESIZER_PROMPT.formatted(userRequest, resultsText.toString()) 
            + ResponseFormatInstructions.getSynthesizerInstructions();

        String response = chatModel.call(new Prompt(synthesizerPrompt))
            .getResult()
            .getOutput()
            .getText();

        return response;
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
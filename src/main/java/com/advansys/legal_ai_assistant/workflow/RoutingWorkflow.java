package com.advansys.legal_ai_assistant.workflow;

import com.advansys.legal_ai_assistant.agent.AgentType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RoutingWorkflow {

    private static final Logger log = LoggerFactory.getLogger(RoutingWorkflow.class);

    private final ChatModel chatModel;

    private static final String ROUTING_SYSTEM_PROMPT = """
        You are a routing classifier for a Legal AI Assistant system. Your job is to analyze
        user queries and determine which specialized agent should handle them.

        Available agents:
        1. LEGAL_RESEARCH - For queries about case law, statutes, regulations, legal precedents,
           legal research requests, understanding laws, and finding legal authorities.
           Keywords: case law, statute, regulation, precedent, ruling, court decision, legal research

        2. CONTRACT_ANALYSIS - For queries involving contract review, analysis of agreements,
           identifying contract risks, explaining contract terms, comparing contracts.
           Keywords: contract, agreement, clause, terms, NDA, lease, employment contract, review

        3. DOCUMENT_DRAFTING - For requests to create, draft, or write legal documents,
           letters, agreements, notices, or any legal correspondence.
           Keywords: draft, write, create, prepare, template, letter, notice, document

        4. GENERAL_LEGAL - For general legal questions, explanations of legal concepts,
           rights inquiries, process questions, and anything that doesn't fit other categories.
           Keywords: what is, how does, explain, rights, process, general question

        Respond with ONLY the agent type name in uppercase, nothing else.
        Examples:
        - "What does force majeure mean?" -> GENERAL_LEGAL
        - "Can you review this NDA?" -> CONTRACT_ANALYSIS
        - "Find cases about copyright infringement" -> LEGAL_RESEARCH
        - "Draft an employment agreement" -> DOCUMENT_DRAFTING
        """;

    public RoutingWorkflow(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public AgentType route(String userInput) {
        log.info("Routing query: {}", truncate(userInput, 100));

        try {
            Prompt prompt = new Prompt(List.of(
                new SystemMessage(ROUTING_SYSTEM_PROMPT),
                new UserMessage(userInput)
            ));

            String response = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText()
                .trim()
                .toUpperCase();

            log.debug("Router response: {}", response);

            AgentType agentType = parseAgentType(response);
            log.info("Routed to: {}", agentType.getDisplayName());

            return agentType;
        } catch (Exception e) {
            log.error("Routing failed, defaulting to GENERAL_LEGAL: {}", e.getMessage());
            return AgentType.GENERAL_LEGAL;
        }
    }

    private AgentType parseAgentType(String response) {
        String cleaned = response.replaceAll("[^A-Z_]", "");

        for (AgentType type : AgentType.values()) {
            if (cleaned.contains(type.name())) {
                return type;
            }
        }

        if (cleaned.contains("RESEARCH")) return AgentType.LEGAL_RESEARCH;
        if (cleaned.contains("CONTRACT")) return AgentType.CONTRACT_ANALYSIS;
        if (cleaned.contains("DRAFT")) return AgentType.DOCUMENT_DRAFTING;

        return AgentType.GENERAL_LEGAL;
    }

    public boolean isComplexQuery(String userInput) {
        log.debug("Checking if query is complex: {}", truncate(userInput, 50));

        String checkPrompt = """
            Analyze this legal query and determine if it requires multiple specialized agents
            to provide a complete answer. A complex query might need:
            - Both research AND document drafting
            - Contract analysis AND legal research
            - Multiple areas of legal expertise

            Respond with only YES or NO.

            Query: %s
            """.formatted(userInput);

        try {
            String response = chatModel.call(new Prompt(checkPrompt))
                .getResult()
                .getOutput()
                .getText()
                .trim()
                .toUpperCase();

            boolean isComplex = response.contains("YES");
            log.info("Query complexity check: {}", isComplex ? "COMPLEX" : "SIMPLE");
            return isComplex;
        } catch (Exception e) {
            log.error("Complexity check failed: {}", e.getMessage());
            return false;
        }
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
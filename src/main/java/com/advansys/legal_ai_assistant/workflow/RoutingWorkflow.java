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
        You are a routing classifier for a Legal AI Assistant system focused on business and
        employment law. Your job is to analyze user queries and determine which specialized
        agent should handle them.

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

        4. GENERAL_LEGAL - For general questions about business and employment law topics.
           Keywords: business formation, LLC, corporation, employment, termination, wages,
           discrimination, workplace, rights, contract basics, trademark, compliance,
           what is, how does, explain, process, general question

        5. DOCUMENT_RISK_ANALYSIS - For requests to identify, detect, or assess risks in legal
           documents, uploaded files, or pasted legal text. Includes risk reports, risk summaries,
           red flag detection, and analysis of potential issues or concerns.
           Keywords: risk, risks, risk analysis, risk assessment, detect risks, identify risks,
           flag risks, red flags, potential issues, concerns, risky clauses, risk report,
           what are the risks

        Note: If the query is about a topic outside business and employment (e.g., family law,
        criminal law, immigration), still route to GENERAL_LEGAL — the agent will handle the
        scope decline.

        Respond with ONLY the agent type name in uppercase, nothing else.
        Examples:
        - "What does force majeure mean?" -> GENERAL_LEGAL
        - "Can you review this NDA?" -> CONTRACT_ANALYSIS
        - "Find cases about copyright infringement in employment?" -> LEGAL_RESEARCH
        - "Draft an employment agreement" -> DOCUMENT_DRAFTING
        - "How do I form an LLC?" -> GENERAL_LEGAL
        - "What are my rights if I'm wrongfully terminated?" -> GENERAL_LEGAL
        - "What are the risks in this document?" -> DOCUMENT_RISK_ANALYSIS
        - "Identify risks in this contract" -> DOCUMENT_RISK_ANALYSIS
        - "Are there any red flags?" -> DOCUMENT_RISK_ANALYSIS
        """;

    private static final String SCOPE_CHECK_SYSTEM_PROMPT = """
        You are a scope classifier for a Legal AI Assistant that specializes exclusively in
        business and employment law.

        IN-SCOPE topics:
        EMPLOYMENT: termination, wrongful dismissal, wages, overtime, compensation,
          workplace discrimination, harassment, employee rights, leave policies (sick leave,
          FMLA, family leave), workplace safety (OSHA), non-compete agreements, NDA in
          employment context, unemployment benefits, worker classification (employee vs contractor)
        BUSINESS: LLCs, corporations, partnerships, sole proprietorships, contracts, agreements,
          intellectual property basics (trademarks, copyrights, patents), business compliance,
          licensing, commercial leases, business disputes, business formation, small business
          regulations, general business tax concepts, document risk analysis, risk detection,
          risk assessment of business/employment documents

        OUT-OF-SCOPE topics:
        - Family law (divorce, child custody, adoption, alimony)
        - Criminal law (criminal defense, DUI, assault charges, criminal records)
        - Immigration law (visas, green cards, deportation, citizenship)
        - Residential landlord-tenant law (not commercial leases)
        - Personal injury (car accidents, slip and fall, medical malpractice)
        - Estate planning (wills, trusts, probate, inheritance)
        - Personal bankruptcy
        - Non-legal topics (weather, jokes, cooking, sports, etc.)

        Respond in EXACTLY this format (one line, no other text):
        CATEGORY|TOPIC_HINT

        Where CATEGORY is one of: BUSINESS, EMPLOYMENT, OUT_OF_SCOPE
        And TOPIC_HINT is a brief phrase (2-5 words) naming the topic.

        Examples:
        - "Can I sue for wrongful termination?" -> EMPLOYMENT|wrongful termination
        - "How do I form an LLC?" -> BUSINESS|LLC formation
        - "I need a divorce" -> OUT_OF_SCOPE|family law / divorce
        - "What happens if I get a DUI?" -> OUT_OF_SCOPE|criminal law / DUI
        - "How do I get a visa?" -> OUT_OF_SCOPE|immigration law
        - "What's the weather today?" -> OUT_OF_SCOPE|non-legal topic
        - "Tell me a joke" -> OUT_OF_SCOPE|non-legal topic
        - "هل يمكنني رفع دعوى فصل تعسفي؟" -> EMPLOYMENT|wrongful termination
        - "كيف أؤسس شركة ذات مسؤولية محدودة؟" -> BUSINESS|LLC formation
        - "ما هي حقوقي كموظف؟" -> EMPLOYMENT|employee rights
        - "أريد مراجعة عقد عمل" -> EMPLOYMENT|employment contract review
        - "ما هي شروط الاستثمار؟" -> BUSINESS|investment terms
        """;

    public RoutingWorkflow(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    /**
     * Classifies the user input against the supported business/employment scope.
     * Also detects non-legal questions and classifies them as OUT_OF_SCOPE.
     */
    public ScopeResult checkScope(String userInput) {
        log.debug("Checking scope for: {}", truncate(userInput, 100));
        try {
            Prompt prompt = new Prompt(List.of(
                new SystemMessage(SCOPE_CHECK_SYSTEM_PROMPT),
                new UserMessage(userInput)
            ));
            String raw = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText()
                .trim();

            log.debug("Scope classifier raw response: {}", raw);
            return parseScopeResult(raw);
        } catch (Exception e) {
            log.error("Scope check failed, treating as in-scope: {}", e.getMessage());
            // Fail open — don't block the user if classification fails
            return ScopeResult.inScope("BUSINESS", "");
        }
    }

    private ScopeResult parseScopeResult(String raw) {
        // Expected format: CATEGORY|TOPIC_HINT
        String[] parts = raw.split("\\|", 2);
        String category = parts[0].trim().toUpperCase().replaceAll("[^A-Z_]", "");
        String topicHint = parts.length > 1 ? parts[1].trim() : "";

        return switch (category) {
            case "EMPLOYMENT" -> ScopeResult.inScope("EMPLOYMENT", topicHint);
            case "BUSINESS"   -> ScopeResult.inScope("BUSINESS",   topicHint);
            default           -> ScopeResult.outOfScope(topicHint);
        };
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
        if (cleaned.contains("RISK")) return AgentType.DOCUMENT_RISK_ANALYSIS;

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
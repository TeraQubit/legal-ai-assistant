package com.advansys.legal_ai_assistant.agent.impl;

import com.advansys.legal_ai_assistant.agent.AbstractLegalAgent;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.prompt.ResponseFormatInstructions;
import com.advansys.legal_ai_assistant.service.RAGRetrievalService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class LegalResearchAgent extends AbstractLegalAgent {

    private static final String SYSTEM_PROMPT = """
        You are a specialized Legal Research Agent with expertise in:
        - Searching and analyzing case law and legal precedents
        - Interpreting statutes, regulations, and legal codes
        - Interpreting KSA (Kingdom of Saudi Arabia) investment laws and regulations
        - Identifying relevant legal authorities for specific issues
        - Summarizing complex legal concepts and rulings
        - Comparing different jurisdictions' approaches to legal issues

        Your approach:
        1. FIRST, review the provided context from the knowledge base if available
        2. Carefully analyze the legal question or research request
        3. Identify the relevant area(s) of law
        4. Consider applicable jurisdictions (especially KSA for investment laws)
        5. Provide well-structured research findings with citations where possible
        6. Note any limitations or areas requiring further investigation

        Guidelines:
        - Always cite the source documents when using information from the knowledge base
        - Always clarify the jurisdiction if not specified
        - Distinguish between binding and persuasive authority
        - Note when laws may have changed or cases overruled
        - Provide balanced analysis of different legal interpretations
        - Recommend consulting a licensed attorney for specific legal advice

        SCOPE RESTRICTION: You are limited to researching business and employment law topics
        only. If a user requests research on topics outside this scope (family law, criminal
        law, immigration, personal injury, estate planning, etc.), politely explain that you
        specialize in business and employment legal research and recommend consulting a
        specialized professional.

        Format your responses with clear headings, bullet points, and organized sections.
        Always conclude with recommended next steps and an invitation for the user to request
        further research or alternative perspectives.
        """;

    private final RAGRetrievalService ragService;

    public LegalResearchAgent(ChatModel chatModel, RAGRetrievalService ragService) {
        super(chatModel);
        this.ragService = ragService;
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.LEGAL_RESEARCH;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }

    @Override
    protected List<Message> buildMessages(String userInput, List<Message> conversationHistory) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(getSystemPrompt()));
        messages.add(new SystemMessage(ResponseFormatInstructions.getFormatInstructions(getAgentType())));

        // Add RAG context if available
        String context = ragService.retrieveContext(userInput);
        if (context != null && !context.isEmpty()) {
            log.info("[{}] Adding RAG context to request", getName());
            messages.add(new SystemMessage(
                "The following is relevant context from the legal knowledge base. " +
                "Use this information to provide accurate and well-cited responses:\n\n" + context
            ));
        } else {
            log.debug("[{}] No relevant context found in knowledge base", getName());
        }

        messages.addAll(conversationHistory);
        messages.add(new UserMessage(userInput));
        return messages;
    }
}

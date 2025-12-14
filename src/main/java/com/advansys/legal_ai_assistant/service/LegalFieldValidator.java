package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class LegalFieldValidator {

    private static final Logger log = LoggerFactory.getLogger(LegalFieldValidator.class);

    private final ChatModel chatModel;

    private static final String VALIDATION_PROMPT = """
        You are a classifier that determines if a question is related to the legal field.

        Legal field questions include:
        - Questions about laws, regulations, statutes, or legal codes
        - Questions about contracts, agreements, or legal documents
        - Questions about legal procedures, court processes, or litigation
        - Questions about legal rights, obligations, or liabilities
        - Questions about specific areas of law (criminal, civil, corporate, intellectual property, etc.)
        - Questions about legal terminology or concepts
        - Questions about legal advice or guidance
        - Questions about legal cases or precedents

        Non-legal questions include:
        - General knowledge questions
        - Questions about other professions or fields
        - Personal advice not related to legal matters
        - Technical questions unrelated to law
        - Small talk or greetings (unless they're part of a legal conversation)

        Question: {question}

        Respond with ONLY "LEGAL" or "NON_LEGAL" - nothing else.
        """;

    public LegalFieldValidator(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public boolean isLegalQuestion(String question) {
        if (question == null || question.trim().isEmpty()) {
            return false;
        }

        try {
            log.info("Validating if question is legal-related: {}", truncate(question, 100));

            PromptTemplate promptTemplate = new PromptTemplate(VALIDATION_PROMPT);
            Prompt prompt = promptTemplate.create(Map.of("question", question));

            String response = chatModel.call(prompt).getResult().getOutput().getText().trim().toUpperCase();
            log.debug("Validation response: {}", response);

            boolean isLegal = response.contains("LEGAL") && !response.contains("NON_LEGAL");
            log.info("Question classified as: {}", isLegal ? "LEGAL" : "NON-LEGAL");

            return isLegal;

        } catch (Exception e) {
            log.error("Error validating legal question: {}", e.getMessage(), e);
            // In case of error, default to allowing the question
            return true;
        }
    }

    public String getNonLegalResponseMessage() {
        return """
            I apologize, but I'm a specialized Legal AI Assistant and can only help with legal-related questions.

            I can assist you with:
            • Legal research (case law, statutes, precedents)
            • Contract analysis and review
            • Legal document drafting
            • General legal questions and guidance

            Please feel free to ask me any legal-related question!
            """;
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class LegalFieldValidator {

    private static final Logger log = LoggerFactory.getLogger(LegalFieldValidator.class);

    private final ChatModel chatModel;
    private final ChatMemory chatMemory;

    // Greetings and polite conversation starters that should always be allowed
    private static final Set<String> ALLOWED_GREETINGS = Set.of(
        "hi", "hello", "hey", "greetings", "good morning", "good afternoon",
        "good evening", "thanks", "thank you", "bye", "goodbye", "ok", "okay"
    );

    // Patterns for obviously off-topic questions
    private static final Set<Pattern> OFF_TOPIC_PATTERNS = Set.of(
        Pattern.compile(".*\\b(weather|temperature|climate|forecast)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(recipe|cook|food|meal|restaurant)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(movie|film|tv show|series|netflix)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(sport|football|soccer|basketball|game)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(music|song|album|artist|band)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(travel|vacation|holiday|trip)\\b.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*\\b(joke|funny|humor)\\b.*", Pattern.CASE_INSENSITIVE)
    );

    private static final String VALIDATION_PROMPT = """
        You are a classifier that determines if a question is related to the legal field or professional legal assistance.

        ALLOW these types of questions:
        - Questions about laws, regulations, statutes, or legal codes
        - Questions about contracts, agreements, or legal documents
        - Questions about legal procedures, court processes, or litigation
        - Questions about legal rights, obligations, or liabilities
        - Questions about specific areas of law (criminal, civil, corporate, intellectual property, etc.)
        - Questions about legal terminology or concepts
        - Questions about legal advice or guidance
        - Questions about legal cases or precedents

        REJECT these types of questions:
        - Questions about weather, sports, entertainment, cooking, travel
        - Technical questions completely unrelated to law (e.g., programming, engineering)
        - Medical or health questions (unless related to medical law/malpractice)
        - General knowledge questions with no legal aspect
        - Questions asking for non-legal professional services

        Question: {question}

        Respond with ONLY "LEGAL" or "NON_LEGAL" - nothing else.
        """;

    public LegalFieldValidator(ChatModel chatModel, ChatMemory chatMemory) {
        this.chatModel = chatModel;
        this.chatMemory = chatMemory;
    }

    public boolean isLegalQuestion(String question) {
        if (question == null || question.trim().isEmpty()) {
            return false;
        }

        String normalizedQuestion = question.trim().toLowerCase();

        try {
            log.info("Validating if question is legal-related: {}", truncate(question, 100));

            // 1. Quick reject obviously off-topic questions (weather, sports, etc.)
            if (isObviouslyOffTopic(normalizedQuestion)) {
                log.info("Question classified as: OFF-TOPIC (rejected)");
                return false;
            }

            // 2. Allow greetings and polite conversation - let the legal agent handle naturally
            if (isSimpleGreeting(normalizedQuestion)) {
                log.info("Question classified as: GREETING (allowed - agent will respond professionally)");
                return true;
            }

            // 3. Use AI to classify ambiguous questions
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

    private boolean isSimpleGreeting(String normalizedQuestion) {
        // Check if the entire message is just a greeting (5 words or less)
        String[] words = normalizedQuestion.split("\\s+");
        if (words.length <= 5) {
            for (String greeting : ALLOWED_GREETINGS) {
                if (normalizedQuestion.equals(greeting) ||
                    normalizedQuestion.startsWith(greeting + " ") ||
                    normalizedQuestion.endsWith(" " + greeting) ||
                    normalizedQuestion.contains(" " + greeting + " ")) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isObviouslyOffTopic(String question) {
        for (Pattern pattern : OFF_TOPIC_PATTERNS) {
            if (pattern.matcher(question).matches()) {
                return true;
            }
        }
        return false;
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
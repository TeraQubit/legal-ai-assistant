package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.Clause;
import com.advansys.legal_ai_assistant.analysis.model.ClauseType;
import com.advansys.legal_ai_assistant.analysis.model.ConfidenceLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Extracts clauses from contract text using LLM structured output with a heuristic fallback.
 */
@Component
public class ClauseExtractionEngine {

    private static final Logger log = LoggerFactory.getLogger(ClauseExtractionEngine.class);

    private static final int LARGE_CONTRACT_THRESHOLD_CHARS = 50_000;
    private static final int CHUNK_SIZE_CHARS = 10_000;

    private final ChatClient chatClient;

    public ClauseExtractionEngine(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public List<Clause> extractClauses(String contractText) {
        if (contractText == null || contractText.isBlank()) {
            return Collections.emptyList();
        }

        if (contractText.length() > LARGE_CONTRACT_THRESHOLD_CHARS) {
            return extractClausesChunked(contractText);
        }

        return extractClausesFromText(contractText, 0);
    }

    private List<Clause> extractClausesChunked(String contractText) {
        List<Clause> allClauses = new ArrayList<>();
        int offset = 0;
        while (offset < contractText.length()) {
            int end = Math.min(offset + CHUNK_SIZE_CHARS, contractText.length());
            String chunk = contractText.substring(offset, end);
            List<Clause> chunkClauses = extractClausesFromText(chunk, offset);
            allClauses.addAll(chunkClauses);
            offset = end;
        }
        return allClauses;
    }

    private List<Clause> extractClausesFromText(String contractText, int offset) {
        try {
            return chatClient.prompt()
                .user(buildPrompt(contractText))
                .call()
                .entity(new ParameterizedTypeReference<List<Clause>>() {});
        } catch (Exception ex) {
            log.debug("Falling back to heuristic clause extraction: {}", ex.getMessage());
            return heuristicExtraction(contractText, offset);
        }
    }

    private String buildPrompt(String contractText) {
        return """
            Analyze the following contract and extract all clauses.
            For each clause, return:
            - id (UUID)
            - type (one of the predefined clause types)
            - text (full clause text)
            - startPosition
            - endPosition
            - pageNumber (optional)
            - confidence (HIGH, MEDIUM, LOW)
            - subClauses (optional)

            Supported clause types: %s

            Contract:
            %s
            """.formatted(List.of(ClauseType.values()), contractText);
    }

    private List<Clause> heuristicExtraction(String contractText, int offset) {
        List<Clause> clauses = new ArrayList<>();
        String lower = contractText.toLowerCase(Locale.ENGLISH);
        for (ClauseType type : ClauseType.values()) {
            String keyword = type.getDisplayName().toLowerCase(Locale.ENGLISH);
            int index = lower.indexOf(keyword);
            if (index >= 0) {
                int start = Math.max(0, contractText.lastIndexOf('\n', index));
                int end = contractText.indexOf('\n', index + keyword.length());
                if (end < 0) {
                    end = Math.min(contractText.length(), index + 300);
                }
                String text = contractText.substring(start, end).trim();
                clauses.add(new Clause(
                    UUID.randomUUID(),
                    type,
                    text,
                    offset + start,
                    offset + end,
                    null,
                    ConfidenceLevel.HIGH,
                    List.of()
                ));
            }
        }
        return clauses;
    }
}

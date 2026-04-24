package com.advansys.legal_ai_assistant.agent;

import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.prompt.LegalTerminologyGlossary;
import com.advansys.legal_ai_assistant.prompt.ResponseFormatInstructions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class AbstractLegalAgent implements LegalAgent {

    protected final Logger log = LoggerFactory.getLogger(getClass());
    protected final ChatModel chatModel;

    protected AbstractLegalAgent(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public AgentResponse process(String userInput, List<Message> conversationHistory) {
        return process(userInput, conversationHistory, null);
    }

    public AgentResponse process(String userInput, List<Message> conversationHistory, LanguageCode outputLanguage) {
        log.info("[{}] ===== PROCESSING REQUEST (SYNC) =====", getName());
        log.info("[{}] Input: {}", getName(), truncate(userInput, 100));
        log.info("[{}] History size: {}", getName(), conversationHistory.size());
        log.info("[{}] Output language: {}", getName(), outputLanguage != null ? outputLanguage : "default");

        try {
            List<Message> messages = buildMessages(userInput, conversationHistory, outputLanguage);
            Prompt prompt = new Prompt(messages);

            log.info("[{}] Calling ChatModel with {} messages", getName(), messages.size());
            log.info("[{}] ===== PROMPT TO BE SENT TO AI MODEL =====", getName());
            for (int i = 0; i < messages.size(); i++) {
                Message msg = messages.get(i);
                log.info("[{}] Message {}: Type={}, Content={}", getName(), i,
                    msg.getClass().getSimpleName(), truncate(msg.getText(), 200));
            }
            log.info("[{}] ===== END OF PROMPT =====", getName());
            log.info("[{}] Sending request to OpenAI API...", getName());

            String response = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText();

            log.info("[{}] ===== RESPONSE RECEIVED =====", getName());
            log.info("[{}] Response length: {}", getName(), response.length());
            log.info("[{}] Response: {}", getName(), response);

            return AgentResponse.success(response, getAgentType(), Map.of(
                "inputLength", userInput.length(),
                "historySize", conversationHistory.size()
            ));
        } catch (Exception e) {
            log.error("[{}] ===== ERROR PROCESSING REQUEST FROM OPENAI API =====", getName());
            log.error("[{}] Error class: {}", getName(), e.getClass().getName());
            log.error("[{}] Error message: {}", getName(), e.getMessage());
            if (e.getCause() != null) {
                log.error("[{}] Caused by: {} - {}", getName(),
                    e.getCause().getClass().getName(), e.getCause().getMessage());
            }
            log.error("[{}] Full stack trace: ", getName(), e);

            // Check for common OpenAI API errors
            String errorMsg = e.getMessage();
            if (errorMsg != null) {
                if (errorMsg.contains("401") || errorMsg.contains("Unauthorized")) {
                    log.error("[{}] *** AUTHENTICATION ERROR - API Key is invalid or missing ***", getName());
                } else if (errorMsg.contains("429") || errorMsg.contains("rate limit")) {
                    log.error("[{}] *** RATE LIMIT ERROR - Too many requests ***", getName());
                } else if (errorMsg.contains("403") || errorMsg.contains("Forbidden")) {
                    log.error("[{}] *** PERMISSION ERROR - API Key lacks access to this model ***", getName());
                } else if (errorMsg.contains("timeout")) {
                    log.error("[{}] *** TIMEOUT ERROR - Request took too long ***", getName());
                } else if (errorMsg.contains("Connection") || errorMsg.contains("network")) {
                    log.error("[{}] *** NETWORK ERROR - Cannot connect to OpenAI API ***", getName());
                }
            }
            log.error("[{}] ===== END OF ERROR DETAILS =====", getName());
            return AgentResponse.error("Failed to process request: " + e.getMessage(), getAgentType());
        }
    }

    @Override
    public Flux<String> processStream(String userInput, List<Message> conversationHistory) {
        return processStream(userInput, conversationHistory, null);
    }

    public Flux<String> processStream(String userInput, List<Message> conversationHistory, LanguageCode outputLanguage) {
        log.info("[{}] Starting streaming request: {}", getName(), truncate(userInput, 100));

        List<Message> messages = buildMessages(userInput, conversationHistory, outputLanguage);
        Prompt prompt = new Prompt(messages);

        log.info("[{}] Stream - Message count: {}", getName(), messages.size());
        log.info("[{}] ===== PROMPT TO BE SENT TO AI MODEL =====", getName());
        for (int i = 0; i < messages.size(); i++) {
            Message msg = messages.get(i);
            log.info("[{}] Message {}: Type={}, Content={}", getName(), i,
                msg.getClass().getSimpleName(), truncate(msg.getText(), 200));
        }
        log.info("[{}] ===== END OF PROMPT =====", getName());
        log.info("[{}] Calling chatModel.stream() to connect to OpenAI API...", getName());

        StringBuilder fullResponse = new StringBuilder();

        return chatModel.stream(prompt)
            .doOnSubscribe(s -> {
                log.info("[{}] ===== STREAM SUBSCRIPTION STARTED =====", getName());
                log.info("[{}] Successfully connected to OpenAI API, waiting for response chunks...", getName());
            })
            .doOnNext(response -> {
                log.info("[{}] ===== RAW RESPONSE CHUNK RECEIVED FROM OPENAI =====", getName());
                log.info("[{}] Response object: {}", getName(), response);
                if (response != null) {
                    log.info("[{}] Response.getResult(): {}", getName(), response.getResult());
                    if (response.getResult() != null) {
                        log.info("[{}] Response.getResult().getOutput(): {}", getName(), response.getResult().getOutput());
                        if (response.getResult().getOutput() != null) {
                            String content = response.getResult().getOutput().getText();
                            log.info("[{}] Chunk content (length={}): [{}]", getName(),
                                content != null ? content.length() : 0, content);
                            if (content != null && !content.isEmpty()) {
                                fullResponse.append(content);
                            }
                        } else {
                            log.warn("[{}] Response.getResult().getOutput() is NULL", getName());
                        }
                    } else {
                        log.warn("[{}] Response.getResult() is NULL", getName());
                    }
                } else {
                    log.warn("[{}] Response object is NULL", getName());
                }
                log.info("[{}] ===== END OF CHUNK PROCESSING =====", getName());
            })
            .map(response -> {
                if (response.getResult() != null && response.getResult().getOutput() != null) {
                    String content = response.getResult().getOutput().getText();
                    if (content != null && !content.isEmpty()) {
                        log.debug("[{}] LLM chunk: [{}]", getName(), content);
                        fullResponse.append(content);
                    }
                    return content != null ? content : "";
                }
                return "";
            })
            .doOnError(e -> {
                log.error("[{}] ===== STREAM ERROR FROM OPENAI API =====", getName());
                log.error("[{}] Error class: {}", getName(), e.getClass().getName());
                log.error("[{}] Error message: {}", getName(), e.getMessage());
                if (e.getCause() != null) {
                    log.error("[{}] Caused by: {} - {}", getName(),
                        e.getCause().getClass().getName(), e.getCause().getMessage());
                }
                log.error("[{}] Full stack trace: ", getName(), e);

                // Check for common OpenAI API errors
                String errorMsg = e.getMessage();
                if (errorMsg != null) {
                    if (errorMsg.contains("401") || errorMsg.contains("Unauthorized")) {
                        log.error("[{}] *** AUTHENTICATION ERROR - API Key is invalid or missing ***", getName());
                    } else if (errorMsg.contains("429") || errorMsg.contains("rate limit")) {
                        log.error("[{}] *** RATE LIMIT ERROR - Too many requests ***", getName());
                    } else if (errorMsg.contains("403") || errorMsg.contains("Forbidden")) {
                        log.error("[{}] *** PERMISSION ERROR - API Key lacks access to this model ***", getName());
                    } else if (errorMsg.contains("timeout")) {
                        log.error("[{}] *** TIMEOUT ERROR - Request took too long ***", getName());
                    } else if (errorMsg.contains("Connection") || errorMsg.contains("network")) {
                        log.error("[{}] *** NETWORK ERROR - Cannot connect to OpenAI API ***", getName());
                    }
                }
                log.error("[{}] ===== END OF ERROR DETAILS =====", getName());
            })
            .doOnComplete(() -> {
                log.info("[{}] ===== STREAM COMPLETED =====", getName());
                log.info("[{}] Total response length: {}", getName(), fullResponse.length());
                log.info("[{}] ========== FULL LLM RESPONSE ==========", getName());
                log.info("[{}] {}", getName(), fullResponse.toString());
                log.info("[{}] =========================================", getName());
            });
    }

    protected List<Message> buildMessages(String userInput, List<Message> conversationHistory) {
        return buildMessages(userInput, conversationHistory, null);
    }

    protected List<Message> buildMessages(String userInput, List<Message> conversationHistory, LanguageCode outputLanguage) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(getSystemPrompt()));
        messages.add(new SystemMessage(ResponseFormatInstructions.getFormatInstructions(getAgentType())));
        if (outputLanguage != null) {
            messages.add(new SystemMessage(ResponseFormatInstructions.getLanguageDirective(outputLanguage)));
            messages.add(new SystemMessage(LegalTerminologyGlossary.formatAsSystemPrompt()));
        }
        messages.addAll(conversationHistory);
        messages.add(new UserMessage(userInput));
        return messages;
    }

    protected String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
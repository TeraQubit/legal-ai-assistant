package com.advansys.legal_ai_assistant.agent;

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
        log.info("[{}] Processing request: {}", getName(), truncate(userInput, 100));

        try {
            List<Message> messages = buildMessages(userInput, conversationHistory);
            Prompt prompt = new Prompt(messages);

            String response = chatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText();

            log.info("[{}] Completed processing. Response length: {}", getName(), response.length());

            return AgentResponse.success(response, getAgentType(), Map.of(
                "inputLength", userInput.length(),
                "historySize", conversationHistory.size()
            ));
        } catch (Exception e) {
            log.error("[{}] Error processing request: {}", getName(), e.getMessage(), e);
            return AgentResponse.error("Failed to process request: " + e.getMessage(), getAgentType());
        }
    }

    @Override
    public Flux<String> processStream(String userInput, List<Message> conversationHistory) {
        log.info("[{}] Starting streaming request: {}", getName(), truncate(userInput, 100));

        List<Message> messages = buildMessages(userInput, conversationHistory);
        Prompt prompt = new Prompt(messages);

        StringBuilder fullResponse = new StringBuilder();

        return chatModel.stream(prompt)
            .doOnSubscribe(s -> log.debug("[{}] Stream subscription started", getName()))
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
            .doOnError(e -> log.error("[{}] Stream error: {}", getName(), e.getMessage(), e))
            .doOnComplete(() -> {
                log.info("[{}] Stream completed", getName());
                log.info("[{}] ========== FULL LLM RESPONSE ==========", getName());
                log.info("[{}] {}", getName(), fullResponse.toString());
                log.info("[{}] =========================================", getName());
            });
    }

    protected List<Message> buildMessages(String userInput, List<Message> conversationHistory) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(getSystemPrompt()));
        messages.addAll(conversationHistory);
        messages.add(new UserMessage(userInput));
        return messages;
    }

    protected String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
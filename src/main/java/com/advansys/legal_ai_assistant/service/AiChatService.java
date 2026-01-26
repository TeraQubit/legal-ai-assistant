package com.advansys.legal_ai_assistant.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.advansys.legal_ai_assistant.util.SessionIdUtils;

@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    private final ChatModel chatModel;
    private final ChatMemory chatMemory;

    public AiChatService(ChatModel chatModel, ChatMemory chatMemory) {
        this.chatModel = chatModel;
        this.chatMemory = chatMemory;
    }

    public Flux<String> streamChat(String sessionId, String userMessage) {
        log.info("Starting stream chat for session: {} with message: {}", sessionId, userMessage);

        List<Message> history = chatMemory.get(sessionId);
        log.debug("Retrieved {} messages from chat history", history.size());

        List<Message> messages = new ArrayList<>(history);
        UserMessage userMsg = new UserMessage(userMessage);
        messages.add(userMsg);

        Prompt prompt = new Prompt(messages);
        log.debug("Created prompt with {} messages", messages.size());

        StringBuilder responseBuilder = new StringBuilder();

        return chatModel.stream(prompt)
                .doOnSubscribe(subscription -> log.info("Stream subscription started for session: {}", sessionId))
                .doOnNext(response -> log.debug("Received chunk: {}", response))
                .map(response -> {
                    if (response.getResult() != null && response.getResult().getOutput() != null) {
                        String content = response.getResult().getOutput().getText();
                        log.debug("Extracted content from chunk: [{}]", content);
                        if (content != null) {
                            responseBuilder.append(content);
                        }
                        return content != null ? content : "";
                    }
                    log.warn("Response chunk has null result or output");
                    return "";
                })
                .doOnError(error -> log.error("Error during streaming for session {}: {}", sessionId, error.getMessage(), error))
                .doOnComplete(() -> {
                    String finalResponse = responseBuilder.toString();
                    log.info("Stream completed for session: {}. Total response length: {}", sessionId, finalResponse.length());
                    log.debug("Final response: {}", finalResponse);
                    chatMemory.add(sessionId, List.of(userMsg));
                    chatMemory.add(sessionId, List.of(new AssistantMessage(finalResponse)));
                });
    }

    public String chat(String sessionId, String userMessage) {
        List<Message> history = chatMemory.get(sessionId);

        List<Message> messages = new ArrayList<>(history);
        UserMessage userMsg = new UserMessage(userMessage);
        messages.add(userMsg);

        Prompt prompt = new Prompt(messages);
        ChatResponse response = chatModel.call(prompt);

        String assistantResponse = response.getResult().getOutput().getText();

        chatMemory.add(sessionId, List.of(userMsg));
        chatMemory.add(sessionId, List.of(new AssistantMessage(assistantResponse)));

        return assistantResponse;
    }

    public Flux<String> streamChat(String sessionId, UUID userId, String userMessage) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return streamChat(userSessionId, userMessage);
    }

    public String chat(String sessionId, UUID userId, String userMessage) {
        String userSessionId = SessionIdUtils.buildUserSessionId(userId, sessionId);
        return chat(userSessionId, userMessage);
    }
}
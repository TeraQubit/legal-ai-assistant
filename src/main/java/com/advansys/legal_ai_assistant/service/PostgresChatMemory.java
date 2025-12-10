package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import com.advansys.legal_ai_assistant.repository.ChatMessageRepository;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class PostgresChatMemory implements ChatMemory {

    private final ChatMessageRepository chatMessageRepository;

    public PostgresChatMemory(ChatMessageRepository chatMessageRepository) {
        this.chatMessageRepository = chatMessageRepository;
    }

    @Override
    @Transactional
    public void add(String conversationId, List<Message> messages) {
        for (Message message : messages) {
            String messageType = determineMessageType(message);
            String content = message.getText();

            ChatMessage chatMessage = new ChatMessage(conversationId, messageType, content);
            chatMessageRepository.save(chatMessage);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Message> get(String conversationId) {
        List<ChatMessage> chatMessages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(conversationId);

        List<Message> messages = new ArrayList<>();
        for (ChatMessage chatMessage : chatMessages) {
            Message message = convertToMessage(chatMessage);
            if (message != null) {
                messages.add(message);
            }
        }

        return messages;
    }

    @Override
    @Transactional
    public void clear(String conversationId) {
        chatMessageRepository.deleteBySessionId(conversationId);
    }

    private String determineMessageType(Message message) {
        if (message instanceof UserMessage) {
            return "USER";
        } else if (message instanceof AssistantMessage) {
            return "ASSISTANT";
        } else {
            return "SYSTEM";
        }
    }

    private Message convertToMessage(ChatMessage chatMessage) {
        return switch (chatMessage.getMessageType()) {
            case "USER" -> new UserMessage(chatMessage.getContent());
            case "ASSISTANT" -> new AssistantMessage(chatMessage.getContent());
            default -> null;
        };
    }
}
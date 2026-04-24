package com.advansys.legal_ai_assistant.agent;

import com.advansys.legal_ai_assistant.dto.LanguageCode;
import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

import java.util.List;

public interface LegalAgent {

    AgentType getAgentType();

    String getSystemPrompt();

    AgentResponse process(String userInput, List<Message> conversationHistory);

    Flux<String> processStream(String userInput, List<Message> conversationHistory);

    default Flux<String> processStream(String userInput, List<Message> conversationHistory, LanguageCode outputLanguage) {
        return processStream(userInput, conversationHistory);
    }

    default String getName() {
        return getAgentType().getDisplayName();
    }

    default String getDescription() {
        return getAgentType().getDescription();
    }
}
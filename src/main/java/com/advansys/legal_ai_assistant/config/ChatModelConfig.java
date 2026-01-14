package com.advansys.legal_ai_assistant.config;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Configuration to set the primary ChatModel.
 * Since we have multiple chat models (Anthropic, OpenAI, Google GenAI),
 * we need to specify which one should be used by default for chat/agent functionality.
 *
 * OpenAI GPT-4o is set as the primary chat model for the legal AI assistant agents.
 * Other models are available for specific use cases:
 * - Gemini: Default for PDF extraction
 * - Claude: Available for PDF extraction via extractionStrategy=claude
 */
@Configuration
public class ChatModelConfig {

    /**
     * Marks the OpenAI (GPT-4o) chat model as the primary ChatModel bean.
     * This allows other components that depend on ChatModel to use GPT-4o by default.
     */
    @Bean
    @Primary
    public ChatModel primaryChatModel(OpenAiChatModel openAiChatModel) {
        return openAiChatModel;
    }
}

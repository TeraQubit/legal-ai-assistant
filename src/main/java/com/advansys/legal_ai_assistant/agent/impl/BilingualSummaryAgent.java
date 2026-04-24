package com.advansys.legal_ai_assistant.agent.impl;

import com.advansys.legal_ai_assistant.agent.AbstractLegalAgent;
import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.prompt.BilingualSummaryPrompt;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

@Component
public class BilingualSummaryAgent extends AbstractLegalAgent {

    private LanguageCode currentOutputLanguage = LanguageCode.EN;

    public BilingualSummaryAgent(ChatModel chatModel) {
        super(chatModel);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.BILINGUAL_SUMMARY;
    }

    @Override
    public String getSystemPrompt() {
        return BilingualSummaryPrompt.forLanguage(currentOutputLanguage);
    }

    public void setOutputLanguage(LanguageCode language) {
        this.currentOutputLanguage = language != null ? language : LanguageCode.EN;
    }

    public LanguageCode getOutputLanguage() {
        return currentOutputLanguage;
    }
}

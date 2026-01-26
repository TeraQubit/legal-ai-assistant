package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import com.advansys.legal_ai_assistant.repository.ChatMessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostgresChatMemoryIsolationTest {

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @InjectMocks
    private PostgresChatMemory postgresChatMemory;

    @Captor
    private ArgumentCaptor<ChatMessage> chatMessageCaptor;

    @Test
    void add_shouldStoreUserIdWhenCompositeSessionId() {
        UUID userId = UUID.randomUUID();
        String sessionId = "session-123";
        String compositeId = userId + ":" + sessionId;

        postgresChatMemory.add(compositeId, List.of(new UserMessage("hello")));

        verify(chatMessageRepository).save(chatMessageCaptor.capture());
        ChatMessage saved = chatMessageCaptor.getValue();

        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getSessionId()).isEqualTo(sessionId);
    }

    @Test
    void get_shouldQueryByUserIdAndSessionIdWhenComposite() {
        UUID userId = UUID.randomUUID();
        String sessionId = "session-456";
        String compositeId = userId + ":" + sessionId;

        when(chatMessageRepository.findByUserIdAndSessionIdOrderByCreatedAtAsc(userId, sessionId))
            .thenReturn(List.of());

        postgresChatMemory.get(compositeId);

        verify(chatMessageRepository).findByUserIdAndSessionIdOrderByCreatedAtAsc(userId, sessionId);
    }
}

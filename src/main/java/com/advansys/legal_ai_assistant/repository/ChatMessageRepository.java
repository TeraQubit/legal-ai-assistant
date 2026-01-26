package com.advansys.legal_ai_assistant.repository;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);

    List<ChatMessage> findByUserIdAndSessionIdOrderByCreatedAtAsc(UUID userId, String sessionId);

    void deleteBySessionId(String sessionId);

    void deleteByUserIdAndSessionId(UUID userId, String sessionId);

    long countBySessionId(String sessionId);

    long countByUserIdAndSessionId(UUID userId, String sessionId);

    boolean existsBySessionId(String sessionId);

    boolean existsByUserIdAndSessionId(UUID userId, String sessionId);
}
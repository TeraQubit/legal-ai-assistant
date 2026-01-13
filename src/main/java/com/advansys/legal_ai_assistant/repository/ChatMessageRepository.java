package com.advansys.legal_ai_assistant.repository;

import com.advansys.legal_ai_assistant.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);

    void deleteBySessionId(String sessionId);

    long countBySessionId(String sessionId);

    boolean existsBySessionId(String sessionId);
}
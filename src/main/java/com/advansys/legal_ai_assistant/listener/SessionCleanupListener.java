package com.advansys.legal_ai_assistant.listener;

import com.advansys.legal_ai_assistant.service.SessionDocumentCleanupService;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * HTTP session listener that cleans up session documents when a session is destroyed.
 */
@Component
public class SessionCleanupListener implements HttpSessionListener {

    private static final Logger log = LoggerFactory.getLogger(SessionCleanupListener.class);

    private final SessionDocumentCleanupService cleanupService;

    public SessionCleanupListener(SessionDocumentCleanupService cleanupService) {
        this.cleanupService = cleanupService;
    }

    @Override
    public void sessionCreated(HttpSessionEvent se) {
        log.debug("HTTP session created: {}", se.getSession().getId());
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        String sessionId = se.getSession().getId();
        log.info("HTTP session destroyed, cleaning up: {}", sessionId);

        try {
            cleanupService.cleanupSession(sessionId);
        } catch (Exception e) {
            log.error("Failed to cleanup session on destroy: {}", e.getMessage(), e);
        }
    }
}

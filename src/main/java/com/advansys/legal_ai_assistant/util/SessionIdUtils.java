package com.advansys.legal_ai_assistant.util;

import java.util.UUID;

public final class SessionIdUtils {

    private SessionIdUtils() {
    }

    public static String buildUserSessionId(UUID userId, String browserSessionId) {
        if (userId == null || browserSessionId == null) {
            return browserSessionId;
        }
        return userId + ":" + browserSessionId;
    }

    public static UUID extractUserId(String compositeSessionId) {
        if (compositeSessionId == null) {
            return null;
        }
        String[] parts = compositeSessionId.split(":", 2);
        if (parts.length != 2) {
            return null;
        }
        try {
            return UUID.fromString(parts[0]);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String extractBrowserSessionId(String compositeSessionId) {
        if (compositeSessionId == null) {
            return null;
        }
        String[] parts = compositeSessionId.split(":", 2);
        return parts.length == 2 ? parts[1] : compositeSessionId;
    }
}

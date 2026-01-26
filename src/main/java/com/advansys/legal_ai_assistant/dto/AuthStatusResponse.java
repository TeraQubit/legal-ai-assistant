package com.advansys.legal_ai_assistant.dto;

public record AuthStatusResponse(
    boolean authenticated,
    String username,
    String sessionExpiry
) {
    public static AuthStatusResponse authenticated(String username, String sessionExpiry) {
        return new AuthStatusResponse(true, username, sessionExpiry);
    }

    public static AuthStatusResponse unauthenticated() {
        return new AuthStatusResponse(false, null, null);
    }
}

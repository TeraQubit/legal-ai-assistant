package com.advansys.legal_ai_assistant.dto;

import java.time.Duration;
import java.time.Instant;

public record TokenResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    Instant expiresAt
) {
    public static TokenResponse bearer(String token, Duration validity) {
        return new TokenResponse(
            token,
            "Bearer",
            validity.toSeconds(),
            Instant.now().plus(validity)
        );
    }
}

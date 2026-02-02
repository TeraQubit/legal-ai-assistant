package com.advansys.legal_ai_assistant.security;

import com.advansys.legal_ai_assistant.config.JwtConfig;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    @Test
    void generatesAndValidatesToken() {
        JwtConfig config = new JwtConfig();
        config.setSecret("01234567890123456789012345678901");
        config.setExpirationMs(3600000);

        JwtTokenProvider provider = new JwtTokenProvider(config);

        String token = provider.generateToken("alice");

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getUsername(token)).isEqualTo("alice");
        assertThat(provider.getExpiration(token)).isAfter(Instant.now());
    }
}

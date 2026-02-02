package com.advansys.legal_ai_assistant.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    @Test
    void locksAccountAfterMaxAttempts() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS; i++) {
            service.loginFailed("user1");
        }

        assertThat(service.isBlocked("user1")).isTrue();
        assertThat(service.getLockoutEnd("user1")).isPresent();
    }

    @Test
    void clearsAttemptsAfterSuccess() {
        LoginAttemptService service = new LoginAttemptService();

        for (int i = 0; i < 3; i++) {
            service.loginFailed("user2");
        }

        service.loginSucceeded("user2");

        assertThat(service.isBlocked("user2")).isFalse();
        assertThat(service.getLockoutEnd("user2")).isEmpty();
    }
}

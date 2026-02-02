package com.advansys.legal_ai_assistant.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCKOUT_DURATION = Duration.ofMinutes(15);

    private final Map<String, LoginAttempt> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String username) {
        LoginAttempt attempt = attempts.get(username);
        if (attempt == null) {
            return false;
        }

        if (attempt.lockoutUntil() != null && Instant.now().isBefore(attempt.lockoutUntil())) {
            return true;
        }

        return false;
    }

    public void loginFailed(String username) {
        attempts.compute(username, (key, existing) -> {
            Instant now = Instant.now();
            if (existing == null || existing.isExpired(now)) {
                return new LoginAttempt(username, 1, now, null);
            }
            return existing.incrementFailed(now);
        });
    }

    public void loginSucceeded(String username) {
        attempts.remove(username);
    }

    public Optional<Instant> getLockoutEnd(String username) {
        LoginAttempt attempt = attempts.get(username);
        if (attempt == null) {
            return Optional.empty();
        }
        if (attempt.lockoutUntil() == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(attempt.lockoutUntil())) {
            return Optional.empty();
        }
        return Optional.of(attempt.lockoutUntil());
    }

    @Scheduled(fixedRate = 60000)
    public void cleanupExpiredLockouts() {
        Instant now = Instant.now();
        attempts.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private record LoginAttempt(
        String username,
        int failedCount,
        Instant firstFailedAt,
        Instant lockoutUntil
    ) {
        LoginAttempt incrementFailed(Instant now) {
            int newCount = failedCount + 1;
            Instant newLockout = newCount >= MAX_ATTEMPTS
                ? now.plus(LOCKOUT_DURATION)
                : null;
            return new LoginAttempt(username, newCount, firstFailedAt, newLockout);
        }

        boolean isExpired(Instant now) {
            if (lockoutUntil != null) {
                return now.isAfter(lockoutUntil);
            }
            return now.isAfter(firstFailedAt.plus(LOCKOUT_DURATION));
        }
    }
}

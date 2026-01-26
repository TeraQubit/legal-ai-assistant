package com.advansys.legal_ai_assistant.util;

import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AuthenticationHelper {

    private final UserRepository userRepository;

    public AuthenticationHelper(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<String> getCurrentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof org.springframework.security.core.userdetails.User userDetails) {
            return Optional.ofNullable(userDetails.getUsername());
        }
        if (principal instanceof String principalName && !"anonymousUser".equals(principalName)) {
            return Optional.of(principalName);
        }
        return Optional.empty();
    }

    public Optional<User> getCurrentUser() {
        return getCurrentUsername().flatMap(userRepository::findByUsername);
    }

    public User requireCurrentUser() {
        return getCurrentUser().orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
    }
}

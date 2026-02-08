package com.advansys.legal_ai_assistant.service;

import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import com.advansys.legal_ai_assistant.security.LoginAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.authentication.LockedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class CustomUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

    private static final Logger log = LoggerFactory.getLogger(CustomUserDetailsService.class);

    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;

    public CustomUserDetailsService(UserRepository userRepository, LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> {
                log.warn("Login attempt with unknown username: {}", username);
                return new UsernameNotFoundException("User not found");
            });

        if (user.isAccountLocked() || loginAttemptService.isBlocked(username)) {
            log.warn("Login attempt for locked account: {}", username);
            throw new LockedException("Account is locked");
        }

        log.debug("Loaded user details for username: {}", username);
        String[] roles = isAdminUser(user.getUsername())
            ? new String[] {"ADMIN", "USER"}
            : new String[] {"USER"};

        return org.springframework.security.core.userdetails.User
            .withUsername(user.getUsername())
            .password(user.getPassword())
            .disabled(!user.isEnabled())
            .roles(roles)
            .build();
    }

    @Override
    public UserDetails updatePassword(UserDetails userDetails, String newPassword) {
        User user = userRepository.findByUsername(userDetails.getUsername())
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        user.setPassword(newPassword);
        user.setPasswordUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        String[] roles = isAdminUser(user.getUsername())
            ? new String[] {"ADMIN", "USER"}
            : new String[] {"USER"};

        return org.springframework.security.core.userdetails.User
            .withUsername(user.getUsername())
            .password(newPassword)
            .disabled(!user.isEnabled())
            .roles(roles)
            .build();
    }

    private boolean isAdminUser(String username) {
        return username != null && username.equalsIgnoreCase("admin");
    }

    public void recordLoginFailure(String username) {
        loginAttemptService.loginFailed(username);
        userRepository.findByUsername(username).ifPresent(user -> {
            user.incrementFailedAttempts();
            loginAttemptService.getLockoutEnd(username).ifPresent(lockoutEnd ->
                user.setLockoutEndTime(LocalDateTime.ofInstant(lockoutEnd, ZoneOffset.UTC))
            );
            userRepository.save(user);
        });
    }

    public void recordLoginSuccess(String username) {
        loginAttemptService.loginSucceeded(username);
        userRepository.findByUsername(username).ifPresent(user -> {
            user.resetFailedAttempts();
            userRepository.save(user);
        });
    }
}

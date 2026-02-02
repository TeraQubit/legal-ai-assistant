package com.advansys.legal_ai_assistant.security;

import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import com.advansys.legal_ai_assistant.service.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordMigrationTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Test
    void updatePassword_updatesUserWithEncodedPasswordAndTimestamp() {
        User user = new User();
        user.setUsername("legacyUser");
        user.setPassword("plaintext");
        user.setPasswordUpdatedAt(null);

        when(userRepository.findByUsername("legacyUser")).thenReturn(Optional.of(user));

        CustomUserDetailsService service = new CustomUserDetailsService(userRepository, loginAttemptService);

        UserDetails updated = service.updatePassword(
            org.springframework.security.core.userdetails.User.withUsername("legacyUser")
                .password("plaintext")
                .roles("USER")
                .build(),
            "{bcrypt}$2a$10$hash"
        );

        assertThat(updated.getPassword()).isEqualTo("{bcrypt}$2a$10$hash");
        assertThat(user.getPassword()).isEqualTo("{bcrypt}$2a$10$hash");
        assertThat(user.getPasswordUpdatedAt()).isNotNull();
        assertThat(user.getPasswordUpdatedAt()).isAfterOrEqualTo(LocalDateTime.now().minusSeconds(5));
    }
}

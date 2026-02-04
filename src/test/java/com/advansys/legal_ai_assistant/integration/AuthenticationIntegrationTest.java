package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.ai.openai.api-key=test-key",
    "spring.ai.openai.chat.api-key=test-key",
    "spring.ai.google.genai.project-id=test-project",
    "spring.ai.google.genai.location=test-location",
    "spring.ai.google.genai.enabled=false",
    "jwt.secret=01234567890123456789012345678901",
    "jwt.expiration-ms=3600000"
})
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class AuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setupUser() {
        userRepository.findByUsername("token-user").ifPresent(userRepository::delete);

        User user = new User();
        user.setUsername("token-user");
        user.setPassword(passwordEncoder.encode("token-pass"));
        user.setEnabled(true);
        userRepository.save(user);
    }

    @Test
    void tokenEndpointReturnsJwt() throws Exception {
        mockMvc.perform(post("/api/auth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"token-user\",\"password\":\"token-pass\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }
}

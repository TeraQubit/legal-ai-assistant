package com.advansys.legal_ai_assistant.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import com.advansys.legal_ai_assistant.config.JwtConfig;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import com.advansys.legal_ai_assistant.security.JwtAuthenticationFilter;
import com.advansys.legal_ai_assistant.security.JwtTokenProvider;
import com.advansys.legal_ai_assistant.security.LoginAttemptService;
import com.advansys.legal_ai_assistant.service.CustomUserDetailsService;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import org.springframework.security.authentication.AuthenticationManager;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthenticationHelper authenticationHelper;

    @MockBean
    private AuthenticationManager authenticationManager;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private JwtConfig jwtConfig;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @MockBean
    private LoginAttemptService loginAttemptService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void loginPage_shouldRender() throws Exception {
        mockMvc.perform(get("/login").with(csrf()))
            .andExpect(status().isOk())
            .andExpect(view().name("login"));
    }
}

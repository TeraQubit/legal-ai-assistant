package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.config.JwtConfig;
import com.advansys.legal_ai_assistant.dto.AuthStatusResponse;
import com.advansys.legal_ai_assistant.dto.TokenRequest;
import com.advansys.legal_ai_assistant.dto.TokenResponse;
import com.advansys.legal_ai_assistant.dto.UserInfoResponse;
import com.advansys.legal_ai_assistant.repository.UserRepository;
import com.advansys.legal_ai_assistant.security.JwtTokenProvider;
import com.advansys.legal_ai_assistant.security.LoginAttemptService;
import com.advansys.legal_ai_assistant.service.CustomUserDetailsService;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

@Controller
public class AuthController {

    private final AuthenticationHelper authenticationHelper;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtConfig jwtConfig;
    private final CustomUserDetailsService customUserDetailsService;
    private final LoginAttemptService loginAttemptService;
    private final UserRepository userRepository;

    public AuthController(AuthenticationHelper authenticationHelper,
                          AuthenticationManager authenticationManager,
                          JwtTokenProvider jwtTokenProvider,
                          JwtConfig jwtConfig,
                          CustomUserDetailsService customUserDetailsService,
                          LoginAttemptService loginAttemptService,
                          UserRepository userRepository) {
        this.authenticationHelper = authenticationHelper;
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtConfig = jwtConfig;
        this.customUserDetailsService = customUserDetailsService;
        this.loginAttemptService = loginAttemptService;
        this.userRepository = userRepository;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/api/auth/status")
    @ResponseBody
    public ResponseEntity<AuthStatusResponse> authStatus(HttpServletRequest request) {
        var userOpt = authenticationHelper.getCurrentUser();
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(AuthStatusResponse.unauthenticated());
        }

        String sessionExpiry = null;
        var session = request.getSession(false);
        if (session != null) {
            int maxInactiveSeconds = session.getMaxInactiveInterval();
            sessionExpiry = OffsetDateTime.now(ZoneOffset.UTC)
                .plusSeconds(maxInactiveSeconds)
                .toString();
        }

        return ResponseEntity.ok(AuthStatusResponse.authenticated(userOpt.get().getUsername(), sessionExpiry));
    }

    @GetMapping("/api/auth/me")
    @ResponseBody
    public ResponseEntity<UserInfoResponse> currentUser() {
        var userOpt = authenticationHelper.getCurrentUser();
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        var user = userOpt.get();
        String lastLogin = user.getLastLoginAt() != null ? user.getLastLoginAt().toString() : null;
        return ResponseEntity.ok(new UserInfoResponse(user.getId().toString(), user.getUsername(), lastLogin));
    }

    @PostMapping("/api/auth/token")
    @ResponseBody
    public ResponseEntity<?> token(@Valid @RequestBody TokenRequest request) {
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );
            customUserDetailsService.recordLoginSuccess(request.username());

            String token = jwtTokenProvider.generateToken(request.username());
            Duration validity = Duration.ofMillis(jwtConfig.getExpirationMs());
            return ResponseEntity.ok(TokenResponse.bearer(token, validity));
        } catch (LockedException ex) {
            return ResponseEntity.status(HttpStatus.LOCKED)
                .body(buildLockoutResponse(request.username()));
        } catch (BadCredentialsException ex) {
            customUserDetailsService.recordLoginFailure(request.username());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "error", "invalid_credentials",
                    "message", "Invalid username or password."
                ));
        } catch (AuthenticationException ex) {
            customUserDetailsService.recordLoginFailure(request.username());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "error", "invalid_credentials",
                    "message", "Invalid username or password."
                ));
        }
    }

    private Map<String, Object> buildLockoutResponse(String username) {
        Map<String, Object> response = new HashMap<>();
        response.put("error", "account_locked");
        response.put("message", "Account locked. Try again in 15 minutes.");

        Instant lockoutEnd = loginAttemptService.getLockoutEnd(username).orElseGet(() ->
            userRepository.findByUsername(username)
                .map(user -> user.getLockoutEndTime() != null
                    ? user.getLockoutEndTime().toInstant(ZoneOffset.UTC)
                    : null)
                .orElse(null)
        );

        if (lockoutEnd != null) {
            response.put("lockoutEndsAt", lockoutEnd.atOffset(ZoneOffset.UTC).toString());
        }

        return response;
    }
}

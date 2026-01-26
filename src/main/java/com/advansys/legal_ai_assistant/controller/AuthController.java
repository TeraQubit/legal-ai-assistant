package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.AuthStatusResponse;
import com.advansys.legal_ai_assistant.dto.UserInfoResponse;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Controller
public class AuthController {

    private final AuthenticationHelper authenticationHelper;

    public AuthController(AuthenticationHelper authenticationHelper) {
        this.authenticationHelper = authenticationHelper;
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
}

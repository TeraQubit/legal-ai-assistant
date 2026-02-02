package com.advansys.legal_ai_assistant.dto;

import jakarta.validation.constraints.NotBlank;

public record TokenRequest(
    @NotBlank String username,
    @NotBlank String password
) {}

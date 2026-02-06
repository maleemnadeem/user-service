package com.access.user_service.dto;

import jakarta.validation.constraints.NotBlank;

public record ResendOtpRequest(
        @NotBlank(message = "signupId is required")
        String signupId
) {}

package com.access.user_service.dto;

import jakarta.validation.constraints.NotBlank;

public record SigninRequest(
        @NotBlank(message = "Identifier is required")
        String identifier, // email OR mobile

        @NotBlank(message = "Password is required")
        String password
) {}

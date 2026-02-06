package com.access.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpVerificationRequest(
        @NotBlank(message = "signupId is required")
        String signupId,

        @NotBlank(message = "Email OTP is required")
        @Pattern(regexp = "^\\d{6}$", message = "Invalid email OTP")
        String emailOtp,

        @NotBlank(message = "Mobile OTP is required")
        @Pattern(regexp = "^\\d{6}$", message = "Invalid mobile OTP")
        String mobileOtp) {}

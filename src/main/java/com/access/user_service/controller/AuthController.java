package com.access.user_service.controller;

import com.access.user_service.dto.SignupRequest;
import com.access.user_service.dto.OtpVerificationRequest;
import com.access.user_service.dto.ApiResponse;
import com.access.user_service.dto.ResendOtpRequest;
import com.access.user_service.dto.AuthResponse;
import com.access.user_service.dto.SigninRequest;
import com.access.user_service.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static com.access.user_service.utill.LogMaskingUtil.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;

    @PostMapping("/signup")
    public ResponseEntity<Map<String, String>> signup(
            @Valid @RequestBody SignupRequest request) {
        // Entry point for signup flow; OTPs are generated in service.
        log.info("Signup request received for email={}, mobile={}",
                maskEmail(request.email()), maskMobile(request.mobile()));
        String signupId = authService.signup(request);

        return ResponseEntity.ok(Map.of("signupId", signupId));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse> verifyOtp(
            @Valid @RequestBody OtpVerificationRequest request) {
        // Verifies both email and mobile OTPs before activating user.
        authService.verifyOtp(request);

        return ResponseEntity.ok(
                new ApiResponse("User registered successfully")
        );
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<ApiResponse> resendOtp(@RequestBody ResendOtpRequest request) {
        //Sends the otps codes again.
        authService.resendOtp(request.signupId());

        return ResponseEntity.ok(new ApiResponse("OTP resent"));
    }

    @PostMapping("/signin")
    public ResponseEntity<AuthResponse> signin(
            @Valid @RequestBody SigninRequest request) {
        // Only ACTIVE users are allowed to sign in.
        log.info("Signin request received for identifier={}", maskIdentifier(request.identifier()));
        AuthResponse response = authService.signin(request);

        return ResponseEntity.ok(response);
    }
}

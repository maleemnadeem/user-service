package com.access.user_service.controller;

import org.junit.jupiter.api.Test;
import com.access.user_service.dto.ApiResponse;
import com.access.user_service.dto.AuthResponse;
import com.access.user_service.dto.OtpVerificationRequest;
import com.access.user_service.dto.ResendOtpRequest;
import com.access.user_service.dto.SigninRequest;
import com.access.user_service.dto.SignupRequest;
import com.access.user_service.service.AuthService;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    @Test
    void signup_returnsSignupId() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService);

        SignupRequest request = new SignupRequest(
                "John",
                "john@example.com",
                "9876543210",
                "NY",
                "password123"
        );

        when(authService.signup(any(SignupRequest.class))).thenReturn("signup-123");

        ResponseEntity<Map<String, String>> response = controller.signup(request);

        assertEquals("signup-123", response.getBody().get("signupId"));
        verify(authService).signup(any(SignupRequest.class));
    }

    @Test
    void verifyOtp_returnsOk() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService);

        OtpVerificationRequest request = new OtpVerificationRequest(
                "signup-123",
                "111111",
                "222222"
        );

        ResponseEntity<ApiResponse> response = controller.verifyOtp(request);

        assertEquals("User registered successfully", response.getBody().message());
        verify(authService).verifyOtp(any(OtpVerificationRequest.class));
    }

    @Test
    void resendOtp_returnsOk() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService);

        ResendOtpRequest request = new ResendOtpRequest("signup-123");

        ResponseEntity<ApiResponse> response = controller.resendOtp(request);

        assertEquals("OTP resent", response.getBody().message());
        verify(authService).resendOtp("signup-123");
    }

    @Test
    void signin_returnsToken() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService);

        SigninRequest request = new SigninRequest("john@example.com", "password123");
        when(authService.signin(any(SigninRequest.class))).thenReturn(new AuthResponse("token"));

        ResponseEntity<AuthResponse> response = controller.signin(request);

        assertEquals("token", response.getBody().token());
        verify(authService).signin(any(SigninRequest.class));
    }
}

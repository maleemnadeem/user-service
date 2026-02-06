package com.access.user_service.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    @GetMapping
    public ResponseEntity<Map<String, String>> dashboard(Authentication authentication) {
        // Simple protected endpoint to validate JWT auth.
        String loggedInUser = authentication.getName();

        return ResponseEntity.ok(
                Map.of("message", "Welcome " + loggedInUser)
        );
    }
}

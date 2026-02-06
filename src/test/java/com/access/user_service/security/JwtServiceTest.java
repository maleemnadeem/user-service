package com.access.user_service.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void generateAndValidateToken() {
        String secret = "0123456789abcdef0123456789abcdef"; // 32 bytes
        JwtService jwtService = new JwtService(secret, 3600000L);

        String token = jwtService.generateToken("user@example.com");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("user@example.com", jwtService.extractSubject(token));
    }
}

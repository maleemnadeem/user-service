package com.access.user_service.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardControllerTest {

    @Test
    void dashboard_returnsWelcome() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("john@example.com");

        DashboardController controller = new DashboardController();

        ResponseEntity<Map<String, String>> response = controller.dashboard(authentication);

        assertEquals("Welcome john@example.com", response.getBody().get("message"));
    }
}

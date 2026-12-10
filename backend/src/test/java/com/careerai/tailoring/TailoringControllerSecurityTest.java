package com.careerai.tailoring;

import com.careerai.security.JwtAuthFilter;
import com.careerai.security.JwtService;
import com.careerai.user.AppUser;
import com.careerai.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TailoringController.class)
@Import({com.careerai.security.SecurityConfig.class, JwtAuthFilter.class})
class TailoringControllerSecurityTest {
    private static final String TOKEN = "test-token";

    @Autowired MockMvc mockMvc;

    @MockitoBean TailoringService service;
    @MockitoBean JwtService jwtService;
    @MockitoBean UserRepository userRepository;

    private AppUser user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        user = new AppUser("Test User", "test@example.com", "encoded-password");
        userId = user.getId();
        when(jwtService.subject(TOKEN)).thenReturn(userId.toString());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    }

    @Test
    void rejectsUnauthenticatedSessionListRequest() throws Exception {
        mockMvc.perform(get("/api/v1/tailoring/sessions"))
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    void passesJwtAuthenticatedUserIdentityToSessionList() throws Exception {
        when(service.list(userId)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/tailoring/sessions")
                .header("Authorization", "Bearer " + TOKEN))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()").value(0));

        verify(service).list(userId);
    }

    @Test
    void passesJwtAuthenticatedUserIdentityWhenFetchingASession() throws Exception {
        UUID sessionId = UUID.randomUUID();
        TailoringDtos.SessionResponse response = new TailoringDtos.SessionResponse(
            sessionId, UUID.randomUUID(), "Java Backend Engineer",
            "Java, Spring Boot and microservices", "ollama", "local-model",
            "GENERATED", List.of(), Instant.now(), Instant.now()
        );
        when(service.get(userId, sessionId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/tailoring/sessions/{sessionId}", sessionId)
                .header("Authorization", "Bearer " + TOKEN))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(sessionId.toString()))
            .andExpect(jsonPath("$.status").value("GENERATED"));

        verify(service).get(userId, sessionId);
    }
}

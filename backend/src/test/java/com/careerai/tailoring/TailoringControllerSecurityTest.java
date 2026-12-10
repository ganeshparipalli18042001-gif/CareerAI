package com.careerai.tailoring;

import com.careerai.security.JwtAuthFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TailoringController.class)
@Import(com.careerai.security.SecurityConfig.class)
class TailoringControllerSecurityTest {
    @Autowired MockMvc mockMvc;

    @MockitoBean TailoringService service;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    void rejectsUnauthenticatedSessionListRequest() throws Exception {
        mockMvc.perform(get("/api/v1/tailoring/sessions"))
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    void passesAuthenticatedUserIdentityToSessionList() throws Exception {
        UUID userId = UUID.randomUUID();
        when(service.list(userId)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/tailoring/sessions")
                .with(authentication(new UsernamePasswordAuthenticationToken(
                    userId.toString(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))))))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(content().json("[]"));

        verify(service).list(userId);
    }

    @Test
    void passesAuthenticatedUserIdentityWhenFetchingASession() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        when(service.get(userId, sessionId)).thenReturn(null);

        mockMvc.perform(get("/api/v1/tailoring/sessions/{sessionId}", sessionId)
                .with(authentication(new UsernamePasswordAuthenticationToken(
                    userId.toString(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))))))
            .andExpect(status().isOk());

        verify(service).get(userId, sessionId);
    }
}

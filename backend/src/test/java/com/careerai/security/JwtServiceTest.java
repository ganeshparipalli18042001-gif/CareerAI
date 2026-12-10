package com.careerai.security;

import com.careerai.user.AppUser;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "test-secret-that-is-at-least-32-bytes-long";

    @Test
    void generatesTokenWhoseSubjectIsTheUserId() {
        AppUser user = new AppUser("Test User", "test@example.com", "hashed-password");
        JwtService service = new JwtService(SECRET, 60_000);

        String token = service.generate(user);

        assertEquals(user.getId().toString(), service.subject(token));
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        AppUser user = new AppUser("Test User", "test@example.com", "hashed-password");
        String token = new JwtService(SECRET, 60_000).generate(user);
        JwtService otherService = new JwtService("another-secret-that-is-at-least-32-bytes", 60_000);

        assertThrows(JwtException.class, () -> otherService.subject(token));
    }

    @Test
    void rejectsMalformedToken() {
        JwtService service = new JwtService(SECRET, 60_000);

        assertThrows(JwtException.class, () -> service.subject("not-a-jwt"));
    }

    @Test
    void rejectsSecretShorterThanThirtyTwoBytes() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 60_000));
    }
}

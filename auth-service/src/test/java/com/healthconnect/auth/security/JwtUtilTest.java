package com.healthconnect.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private static final String SECRET =
            "auth-service-hs384-unit-test-secret-with-at-least-48-bytes";

    @Test
    void generatedTokenUsesHs384AndCarriesTheAuthenticatedIdentity() {
        JwtUtil jwtUtil = new JwtUtil(SECRET, 60_000);
        String token = jwtUtil.generateToken("patient@medora.test", "PATIENT");

        Jws<Claims> parsed = Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseClaimsJws(token);

        assertEquals("HS384", parsed.getHeader().getAlgorithm());
        assertEquals("patient@medora.test", parsed.getBody().getSubject());
        assertEquals("PATIENT", parsed.getBody().get("role", String.class));
        assertNotNull(parsed.getBody().getIssuedAt());
        assertNotNull(parsed.getBody().getExpiration());
        assertTrue(parsed.getBody().getExpiration().after(parsed.getBody().getIssuedAt()));
    }
}
package com.healthconnect.prescription.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String USER_ATTRIBUTE = "authenticatedUser";
    public static final String ROLE_ATTRIBUTE = "authenticatedRole";

    private final Key key;

    public JwtAuthenticationFilter(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public static String requireUser(HttpServletRequest request) {
        Object username = request.getAttribute(USER_ATTRIBUTE);
        if (!(username instanceof String value) || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return value;
    }

    public static String requireRole(HttpServletRequest request, String... allowedRoles) {
        requireUser(request);
        Object role = request.getAttribute(ROLE_ATTRIBUTE);
        if (!(role instanceof String value) || Arrays.stream(allowedRoles).noneMatch(value::equals)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return value;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                Claims claims = Jwts.parserBuilder()
                        .setSigningKey(key)
                        .build()
                        .parseClaimsJws(authorization.substring(7))
                        .getBody();
                String username = claims.getSubject();
                String role = claims.get("role", String.class);
                if (username == null || role == null || role.isBlank()) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }
                request.setAttribute(USER_ATTRIBUTE, username);
                request.setAttribute(ROLE_ATTRIBUTE, role);
            } catch (JwtException | IllegalArgumentException exception) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}

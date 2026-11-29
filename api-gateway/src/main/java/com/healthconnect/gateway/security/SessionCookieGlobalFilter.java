package com.healthconnect.gateway.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SessionCookieGlobalFilter implements GlobalFilter {

    private static final String ACCESS_COOKIE = "MEDORA_ACCESS";
    private static final String CSRF_COOKIE = "MEDORA_CSRF";
    private static final String CSRF_HEADER = "X-CSRF-Token";
    private static final Set<String> PUBLIC_AUTH_PATHS = Set.of(
            "/auth/login", "/auth/register");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        String accessToken = cookieValue(exchange, ACCESS_COOKIE);
        boolean publicAuthRequest = isPublicAuthPath(path);

        if (accessToken != null && !publicAuthRequest && requiresCsrf(exchange.getRequest().getMethod())
                && !csrfIsValid(exchange)) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
            byte[] body = "{\"message\":\"CSRF validation failed.\"}".getBytes(StandardCharsets.UTF_8);
            return exchange.getResponse().writeWith(Mono.just(
                    exchange.getResponse().bufferFactory().wrap(body)));
        }

        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(HttpHeaders.COOKIE);
                    if (accessToken != null && !publicAuthRequest) {
                        headers.setBearerAuth(accessToken);
                    }
                })
                .build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    private static boolean isPublicAuthPath(String path) {
        return PUBLIC_AUTH_PATHS.contains(path)
                || path.startsWith("/auth/otp/")
                || path.startsWith("/auth/password-reset");
    }

    private static boolean requiresCsrf(HttpMethod method) {
        return method != HttpMethod.GET && method != HttpMethod.HEAD && method != HttpMethod.OPTIONS;
    }

    private static boolean csrfIsValid(ServerWebExchange exchange) {
        String csrfCookie = cookieValue(exchange, CSRF_COOKIE);
        String csrfHeader = exchange.getRequest().getHeaders().getFirst(CSRF_HEADER);
        if (csrfCookie == null || csrfHeader == null) {
            return false;
        }
        return MessageDigest.isEqual(
                csrfCookie.getBytes(StandardCharsets.UTF_8),
                csrfHeader.getBytes(StandardCharsets.UTF_8));
    }

    private static String cookieValue(ServerWebExchange exchange, String name) {
        var cookies = exchange.getRequest().getCookies().get(name);
        return cookies == null || cookies.isEmpty() ? null : cookies.get(0).getValue();
    }
}

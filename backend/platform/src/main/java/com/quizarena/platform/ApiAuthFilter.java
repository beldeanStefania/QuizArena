package com.quizarena.platform;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Principal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ApiAuthFilter extends OncePerRequestFilter {
    private final NimbusJwtDecoder decoder;
    private final String internalToken;

    public ApiAuthFilter() {
        internalToken = required("INTERNAL_SERVICE_TOKEN");
        decoder = NimbusJwtDecoder.withJwkSetUri(required("OIDC_JWKS_URL")).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(required("OIDC_ISSUER")),
                jwt -> jwt.getAudience().contains("quizarena-api")
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(
                                new OAuth2Error("invalid_token", "Invalid audience", null))));
    }

    public static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable: " + key);
        }
        return value;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        if (path.equals("/health")) {
            chain.doFilter(request, response);
            return;
        }
        if (path.startsWith("/internal/")) {
            String supplied = request.getHeader("X-Internal-Service-Token");
            if (supplied == null || !MessageDigest.isEqual(supplied.getBytes(StandardCharsets.UTF_8),
                    internalToken.getBytes(StandardCharsets.UTF_8))) {
                reject(response, 401, "Invalid service credentials");
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            reject(response, 401, "Bearer token required");
            return;
        }
        ApiUser user;
        try {
            Jwt jwt = decoder.decode(header.substring(7));
            Set<String> roles = new HashSet<>();
            Object access = jwt.getClaims().get("realm_access");
            if (access instanceof Map<?, ?> map && map.get("roles") instanceof List<?> values) {
                values.stream().filter(String.class::isInstance).map(String.class::cast).forEach(roles::add);
            }
            user = new ApiUser(jwt.getSubject(), Set.copyOf(roles));
        } catch (JwtException exception) {
            logger.warn("JWT rejected: " + exception.getMessage());
            reject(response, 401, "Invalid or expired token");
            return;
        }
        if (path.startsWith("/api/quizzes") && !request.getMethod().equals("GET")
                && !user.roles().contains("host")) {
            reject(response, 403, "Host role required");
            return;
        }
        if (path.equals("/api/games") && request.getMethod().equals("POST")
                && !user.roles().contains("host")) {
            reject(response, 403, "Host role required");
            return;
        }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public Principal getUserPrincipal() {
                return user;
            }

            @Override
            public boolean isUserInRole(String role) {
                return user.roles().contains(role);
            }
        }, response);
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        if (status == 401) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        response.getWriter().write(Json.write(Map.of("error", message)));
    }
}

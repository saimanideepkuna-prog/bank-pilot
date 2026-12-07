package com.bankpilot.auth.security;

import com.bankpilot.auth.dto.UserResponse;
import com.bankpilot.auth.exception.UnauthorizedException;
import com.bankpilot.auth.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Deny-by-default x-api-key enforcement; only the allow-list below is reachable without a key. */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "x-api-key";
    public static final String AUTHENTICATED_USER = "bankpilot.authenticatedUser";

    private static final Set<String> PUBLIC_POST_PATHS = Set.of("/auth/signup", "/auth/login");
    private static final Set<String> PUBLIC_EXACT_PATHS = Set.of("/swagger-ui.html", "/v3/api-docs");
    private static final List<String> PUBLIC_PREFIXES = List.of("/swagger-ui/", "/v3/api-docs/");
    private static final List<String> UNSAFE_FRAGMENTS = List.of("..", "//", ";", "%", "\\", "/./");

    private final AuthService authService;
    private final HandlerExceptionResolver exceptionResolver;

    public ApiKeyAuthFilter(AuthService authService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.authService = authService;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (PUBLIC_POST_PATHS.contains(path)) {
            return "POST".equals(request.getMethod());
        }
        if (PUBLIC_EXACT_PATHS.contains(path)) {
            return true;
        }
        return PUBLIC_PREFIXES.stream().anyMatch(path::startsWith)
                && UNSAFE_FRAGMENTS.stream().noneMatch(path::contains);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        UserResponse user;
        try {
            user = authService.resolveApiKey(request.getHeader(API_KEY_HEADER));
        } catch (UnauthorizedException ex) {
            exceptionResolver.resolveException(request, response, null, ex);
            return;
        }
        request.setAttribute(AUTHENTICATED_USER, user);
        chain.doFilter(request, response);
    }
}

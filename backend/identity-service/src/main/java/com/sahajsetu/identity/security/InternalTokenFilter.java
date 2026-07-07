package com.sahajsetu.identity.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Guards /internal/** endpoints, which are meant for other SahajSetu services only
 * (e.g. document-service pushing extracted fields, eligibility-service reading a profile).
 *
 * Phase 1: a shared secret header keeps it simple and explainable.
 * Phase 2: internal endpoints disappear behind the gateway / service mesh (mTLS).
 *
 * NOT a @Component (see JwtAuthFilter for why) — instantiated in SecurityConfig only.
 */
public class InternalTokenFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Token";

    private final String expectedToken;

    public InternalTokenFilter(String expectedToken) {
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/internal/")
                && !expectedToken.equals(request.getHeader(HEADER))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Internal endpoint");
            return;
        }
        filterChain.doFilter(request, response);
    }
}

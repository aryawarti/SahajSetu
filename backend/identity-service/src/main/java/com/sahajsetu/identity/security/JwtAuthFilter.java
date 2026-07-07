package com.sahajsetu.identity.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Reads "Authorization: Bearer <jwt>" on every request, validates it, and puts the
 * citizen's UUID into the SecurityContext. Controllers then read the citizen id from
 * there — never from a request parameter, so a citizen can never ask for someone
 * else's data by tampering with the request.
 *
 * Deliberately NOT a @Component: Spring Boot auto-registers @Component filters on the
 * plain servlet chain as well, so the filter would run twice per request. It is
 * created once in SecurityConfig and lives only inside the security filter chain.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            try {
                UUID citizenId = jwtService.extractCitizenId(header.substring(7));
                var authentication = new UsernamePasswordAuthenticationToken(
                        citizenId, null, List.of());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception e) {
                // Invalid/expired token → no authentication is set and Spring Security
                // rejects the request with 401 further down the chain.
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}

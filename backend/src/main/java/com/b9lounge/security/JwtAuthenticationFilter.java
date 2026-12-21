package com.b9lounge.security;

import com.b9lounge.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashSet;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7);
            Claims claims = jwtService.parseAccessToken(token);
            if (claims != null) {
                Long userId = jwtService.extractUserId(claims);
                userRepository.findById(userId).ifPresent(user -> {
                    if (Boolean.TRUE.equals(user.getIsActive()) && !Boolean.TRUE.equals(user.getIsAccountLocked())) {
                        var permissions = new HashSet<>(userRepository.findPermissionCodesByUserId(user.getId()));
                        AuthUser authUser = AuthUser.from(user, permissions);
                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                authUser, null, authUser.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                });
            }
        }
        chain.doFilter(request, response);
    }
}

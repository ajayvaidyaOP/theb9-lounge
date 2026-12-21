package com.b9lounge.security;

import com.b9lounge.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight in-memory sliding-window rate limiter for sensitive endpoints.
 * (For multi-instance deployments plug Redis or a gateway-level limiter.)
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int authLimit;
    private final int qrLimit;
    private final int apiLimit;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(ObjectMapper objectMapper,
                           @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
                           @Value("${app.security.rate-limit.auth-requests-per-minute:20}") int authLimit,
                           @Value("${app.security.rate-limit.qr-requests-per-minute:30}") int qrLimit,
                           @Value("${app.security.rate-limit.api-requests-per-minute:300}") int apiLimit) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.authLimit = authLimit;
        this.qrLimit = qrLimit;
        this.apiLimit = apiLimit;
    }

    private static final class Window {
        final long windowStart;
        final AtomicInteger count;

        Window(long windowStart, int count) {
            this.windowStart = windowStart;
            this.count = new AtomicInteger(count);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!enabled) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        int limit = resolveLimit(path);
        if (limit <= 0) {
            chain.doFilter(request, response);
            return;
        }
        String bucket = bucketFor(path);
        String ip = clientIp(request);
        // Behind a reverse proxy / preview gateway every browser can appear to come from
        // one IP, so a plain IP bucket lets one noisy client lock everyone else out.
        // Combine the IP with the device fingerprint (sent on every API call) or the
        // bearer token prefix so each browser gets its own allowance.
        String key = bucket + ":" + ip + ":" + clientIdentity(request);
        long now = System.currentTimeMillis();
        long windowMs = 60_000L;
        Window w = windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= windowMs) {
                return new Window(now, 1);
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (w.count.get() > limit) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.fail("Too many requests. Please slow down and try again shortly.", "RATE_LIMITED"));
            return;
        }
        if (windows.size() > 50_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().windowStart >= windowMs);
        }
        chain.doFilter(request, response);
    }

    private int resolveLimit(String path) {
        // Session-bootstrap read: every page load hits this, so it must not consume the
        // small credential-guessing allowance.
        if (path.equals("/api/v1/auth/me")) {
            return apiLimit;
        }
        if (path.startsWith("/api/v1/auth/")) {
            return authLimit;
        }
        if (path.startsWith("/api/v1/qr/")) {
            return qrLimit;
        }
        if (path.startsWith("/api/")) {
            return apiLimit;
        }
        return 0;
    }

    private String bucketFor(String path) {
        if (path.equals("/api/v1/auth/me")) return "api";
        if (path.startsWith("/api/v1/auth/")) return "auth";
        if (path.startsWith("/api/v1/qr/")) return "qr";
        return "api";
    }

    private String clientIdentity(HttpServletRequest request) {
        String fingerprint = request.getHeader("X-Device-Fingerprint");
        if (fingerprint != null && !fingerprint.isBlank()) {
            return fingerprint.length() > 64 ? fingerprint.substring(0, 64) : fingerprint;
        }
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ") && auth.length() > 24) {
            return auth.substring(auth.length() - 16);
        }
        return "anon";
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

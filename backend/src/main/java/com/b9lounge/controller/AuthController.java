package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.security.dto.AuthDtos.*;
import com.b9lounge.security.service.AuthService;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Login, token refresh and password management")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with username/email and password")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        AuthResponse response = authService.login(request, clientIp(http), http.getHeader("User-Agent"));
        return ApiResponse.ok("Signed in successfully", response);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue a new access token")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request, HttpServletRequest http) {
        return ApiResponse.ok(authService.refresh(request, clientIp(http)));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the supplied refresh token")
    public ApiResponse<Void> logout(@RequestBody(required = false) LogoutRequest request) {
        authService.logout(request != null ? request.refreshToken() : null);
        return ApiResponse.ok("Signed out", null);
    }

    @PostMapping("/logout-all")
    @Operation(summary = "Revoke all sessions for the current user")
    public ApiResponse<Void> logoutAll() {
        authService.logoutAll(CurrentUser.id());
        return ApiResponse.ok("All sessions revoked", null);
    }

    @GetMapping("/me")
    @Operation(summary = "Current authenticated user with permissions")
    public ApiResponse<Map<String, Object>> me() {
        AuthUser user = CurrentUser.get();
        return ApiResponse.ok(Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "fullName", user.getFullName(),
                "role", user.getRoleCode(),
                "permissions", user.getPermissions().stream().sorted().toList(),
                "sessions", authService.activeSessionCount(user.getId())));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset token")
    public ApiResponse<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ApiResponse.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a reset token")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok("Password updated. Please sign in.", null);
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change the current user's password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(CurrentUser.id(), request);
        return ApiResponse.ok("Password changed. Please sign in again.", null);
    }

    static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return http.getRemoteAddr();
    }
}

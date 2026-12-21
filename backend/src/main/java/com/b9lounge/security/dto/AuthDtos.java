package com.b9lounge.security.dto;

import jakarta.validation.constraints.*;

import java.util.List;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password,
            String deviceInfo) {
    }

    public record RefreshRequest(@NotBlank(message = "Refresh token is required") String refreshToken) {
    }

    public record LogoutRequest(String refreshToken) {
    }

    public record ForgotPasswordRequest(@NotBlank(message = "Username or email is required") String identifier) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 100, message = "Password must be 8–100 characters") String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "Password must be 8–100 characters") String newPassword) {
    }

    public record UserSummary(
            Long id, String username, String email, String fullName, String phone,
            Long roleId, String roleCode, String roleName, boolean active, boolean locked,
            String lastLoginAt, String createdAt, boolean mustChangePassword) {
    }

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            long expiresInSeconds,
            UserSummary user,
            List<String> permissions) {
    }

    public record ForgotPasswordResponse(String message, String devResetToken) {
    }
}

package com.b9lounge.security.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.LoginHistory;
import com.b9lounge.entity.PasswordResetToken;
import com.b9lounge.entity.RefreshToken;
import com.b9lounge.entity.User;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.JwtService;
import com.b9lounge.security.dto.AuthDtos.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final UserActivityLogRepository userActivityLogRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final boolean exposeDevTokens;
    private final LoginAttemptRecorder attemptRecorder;

    static final int MAX_FAILED_ATTEMPTS = 5;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       LoginHistoryRepository loginHistoryRepository,
                       UserActivityLogRepository userActivityLogRepository,
                       JwtService jwtService,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.seed.apply-demo:true}") boolean exposeDevTokens,
                       LoginAttemptRecorder attemptRecorder) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.userActivityLogRepository = userActivityLogRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.exposeDevTokens = exposeDevTokens;
        this.attemptRecorder = attemptRecorder;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ip, String userAgent) {
        User user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElseGet(() -> userRepository.findByEmailIgnoreCase(request.username().trim()).orElse(null));

        if (user == null) {
            attemptRecorder.recordLoginHistory(null, request.username(), false, "User not found", ip, userAgent);
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password");
        }
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            attemptRecorder.recordLoginHistory(user.getId(), user.getUsername(), false, "Account inactive", ip, userAgent);
            throw ApiException.forbidden("ACCOUNT_DISABLED", "Your account is deactivated. Contact an administrator.");
        }
        if (Boolean.TRUE.equals(user.getIsAccountLocked())) {
            attemptRecorder.recordLoginHistory(user.getId(), user.getUsername(), false, "Account locked", ip, userAgent);
            throw ApiException.forbidden("ACCOUNT_LOCKED", "Your account is locked. Contact an administrator.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            // Written in a separate transaction: this method is @Transactional and the
            // exception below would otherwise roll the attempt counter back to zero.
            int attempts = attemptRecorder.recordFailedAttempt(user.getId(), false);
            attemptRecorder.recordLoginHistory(user.getId(), user.getUsername(), false, "Bad password", ip, userAgent);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                throw ApiException.forbidden("ACCOUNT_LOCKED",
                        "Too many failed attempts. Your account has been locked. Contact an administrator.");
            }
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid username or password");
        }

        user.setFailedLoginAttempts(0);
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp(ip);
        userRepository.save(user);
        recordLogin(user, user.getUsername(), true, null, ip, userAgent);

        var permissions = new HashSet<>(userRepository.findPermissionCodesByUserId(user.getId()));
        AuthUser authUser = AuthUser.from(user, permissions);

        String accessToken = jwtService.generateAccessToken(authUser);
        String refreshValue = jwtService.generateRefreshTokenValue();
        persistRefreshToken(user.getId(), refreshValue, request.deviceInfo(), ip);

        userActivityLogRepository.save(activity(user, "LOGIN", "AUTH", null, "User signed in", ip));

        return new AuthResponse(accessToken, refreshValue, 30L * 60,
                toSummary(user), permissions.stream().sorted().toList());
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request, String ip) {
        String hash = sha256(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Invalid refresh token"));
        if (stored.getRevokedAt() != null) {
            // Replay of a rotated token: revoke the whole family for safety.
            refreshTokenRepository.findByUserIdAndRevokedAtIsNull(stored.getUserId())
                    .forEach(t -> {
                        t.setRevokedAt(LocalDateTime.now());
                        refreshTokenRepository.save(t);
                    });
            throw ApiException.unauthorized("REFRESH_TOKEN_REUSED", "Refresh token reuse detected. Please sign in again.");
        }
        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            stored.setRevokedAt(LocalDateTime.now());
            refreshTokenRepository.save(stored);
            throw ApiException.unauthorized("REFRESH_TOKEN_EXPIRED", "Refresh token expired. Please sign in again.");
        }
        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("USER_NOT_FOUND", "User no longer exists"));
        if (!Boolean.TRUE.equals(user.getIsActive()) || Boolean.TRUE.equals(user.getIsAccountLocked())) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "Your account is not active");
        }

        // Rotate: revoke old, issue new.
        stored.setRevokedAt(LocalDateTime.now());
        refreshTokenRepository.save(stored);

        String newRefresh = jwtService.generateRefreshTokenValue();
        RefreshToken replacement = persistRefreshToken(user.getId(), newRefresh, stored.getDeviceInfo(), ip);
        stored.setReplacedBy(replacement.getId());
        refreshTokenRepository.save(stored);

        var permissions = new HashSet<>(userRepository.findPermissionCodesByUserId(user.getId()));
        AuthUser authUser = AuthUser.from(user, permissions);
        String accessToken = jwtService.generateAccessToken(authUser);
        return new AuthResponse(accessToken, newRefresh, 30L * 60,
                toSummary(user), permissions.stream().sorted().toList());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256(refreshToken)).ifPresent(t -> {
            t.setRevokedAt(LocalDateTime.now());
            refreshTokenRepository.save(t);
        });
    }

    @Transactional
    public void logoutAll(Long userId) {
        refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId).forEach(t -> {
            t.setRevokedAt(LocalDateTime.now());
            refreshTokenRepository.save(t);
        });
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String generic = "If the account exists, a password reset link has been sent.";
        User user = userRepository.findByUsernameIgnoreCase(request.identifier().trim())
                .or(() -> userRepository.findByEmailIgnoreCase(request.identifier().trim())).orElse(null);
        if (user == null) {
            return new ForgotPasswordResponse(generic, null);
        }
        String raw = randomToken();
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(user.getId());
        token.setTokenHash(sha256(raw));
        token.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        passwordResetTokenRepository.save(token);
        // In production, email/SMS the link. In demo mode the token is returned for local testing.
        return new ForgotPasswordResponse(generic, exposeDevTokens ? raw : null);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHashAndUsedAtIsNull(sha256(request.token()))
                .orElseThrow(() -> ApiException.badRequest("INVALID_RESET_TOKEN", "Invalid or expired reset token"));
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("RESET_TOKEN_EXPIRED", "Reset token has expired");
        }
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setFailedLoginAttempts(0);
        user.setIsAccountLocked(false);
        userRepository.save(user);
        token.setUsedAt(LocalDateTime.now());
        passwordResetTokenRepository.save(token);
        logoutAll(user.getId());
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_PASSWORD", "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        logoutAll(userId);
    }

    public List<String> activeSessionCount(Long userId) {
        return refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId).stream()
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(t -> t.getDeviceInfo() == null ? "Unknown device" : t.getDeviceInfo())
                .toList();
    }

    private RefreshToken persistRefreshToken(Long userId, String rawToken, String deviceInfo, String ip) {
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(sha256(rawToken));
        token.setDeviceInfo(deviceInfo);
        token.setIpAddress(ip);
        token.setExpiresAt(jwtService.refreshExpiry().atZone(ZoneId.systemDefault()).toLocalDateTime());
        return refreshTokenRepository.save(token);
    }

    private void recordLogin(User user, String username, boolean success, String reason, String ip, String ua) {
        LoginHistory history = new LoginHistory();
        history.setUserId(user != null ? user.getId() : null);
        history.setUsername(username);
        history.setSuccess(success);
        history.setFailureReason(reason);
        history.setIpAddress(ip);
        history.setUserAgent(ua != null && ua.length() > 255 ? ua.substring(0, 255) : ua);
        loginHistoryRepository.save(history);
    }

    private com.b9lounge.entity.UserActivityLog activity(User user, String activity, String entityType,
                                                          String entityId, String details, String ip) {
        var log = new com.b9lounge.entity.UserActivityLog();
        log.setUserId(user.getId());
        log.setActivity(activity);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        log.setIpAddress(ip);
        return log;
    }

    public UserSummary toSummary(User user) {
        return new UserSummary(
                user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getRoleId(),
                user.getRole() != null ? user.getRole().getCode() : null,
                user.getRole() != null ? user.getRole().getName() : null,
                Boolean.TRUE.equals(user.getIsActive()),
                Boolean.TRUE.equals(user.getIsAccountLocked()),
                user.getLastLoginAt() != null ? user.getLastLoginAt().toString() : null,
                user.getCreatedAt() != null ? user.getCreatedAt().toString() : null,
                Boolean.TRUE.equals(user.getMustChangePassword()));
    }

    public static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

package com.b9lounge.security.service;

import com.b9lounge.entity.LoginHistory;
import com.b9lounge.entity.User;
import com.b9lounge.repository.LoginHistoryRepository;
import com.b9lounge.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists the failed-login counter and login-history row in its own transaction.
 *
 * <p>AuthService.login() is @Transactional and throws after a bad password, which rolls
 * back anything written in that transaction — including the incremented
 * failed_login_attempts value. That silently disabled account lockout: the counter was
 * always rolled back to 0 before the next attempt. Writing the attempt with REQUIRES_NEW
 * commits it even though the caller's transaction rolls back.</p>
 */
@Service
public class LoginAttemptRecorder {

    private final UserRepository userRepository;
    private final LoginHistoryRepository loginHistoryRepository;

    public LoginAttemptRecorder(UserRepository userRepository, LoginHistoryRepository loginHistoryRepository) {
        this.userRepository = userRepository;
        this.loginHistoryRepository = loginHistoryRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailedAttempt(Long userId, boolean lockNow) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return 0;
        }
        int attempts = (user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts()) + 1;
        user.setFailedLoginAttempts(attempts);
        if (lockNow || attempts >= AuthService.MAX_FAILED_ATTEMPTS) {
            user.setIsAccountLocked(true);
        }
        userRepository.save(user);
        return attempts;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginHistory(Long userId, String username, boolean success, String reason, String ip, String ua) {
        LoginHistory history = new LoginHistory();
        history.setUserId(userId);
        history.setUsername(username);
        history.setSuccess(success);
        history.setFailureReason(reason);
        history.setIpAddress(ip);
        history.setUserAgent(ua != null && ua.length() > 255 ? ua.substring(0, 255) : ua);
        loginHistoryRepository.save(history);
    }
}

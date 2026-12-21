package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Multi-layer indoor verification for QR table ordering.
 *
 * Layers (all evaluated server-side; client input is never trusted):
 *   1. Signed rotating QR proof (HMAC window check)                — mandatory
 *   2. Active table session already verified for this device      — fast path
 *   3. GPS geofence (haversine distance <= configured radius)      — mandatory when enabled
 *   4. Restaurant Wi-Fi SSID (browser-reported, best-effort)       — when configured
 *   5. Staff-issued 4-digit table code (session staff code hash)   — fallback
 *
 * Device fingerprint match + short session TTL restrict an authorised scan to the current
 * visit and prevent a screenshot from granting unlimited ordering from elsewhere.
 */
@Service
public class QrVerificationService {

    private final QrTokenService qrTokenService;
    private final QrCodeRepository qrCodeRepository;
    private final RestaurantTableRepository tableRepository;
    private final TableSessionRepository sessionRepository;
    private final QrVerificationLogRepository verificationLogRepository;
    private final SettingsService settings;
    private final NotificationService notificationService;

    private static final int MAX_VERIFY_ATTEMPTS_PER_DEVICE = 30;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public QrVerificationService(QrTokenService qrTokenService, QrCodeRepository qrCodeRepository,
                                 RestaurantTableRepository tableRepository, TableSessionRepository sessionRepository,
                                 QrVerificationLogRepository verificationLogRepository, SettingsService settings,
                                 NotificationService notificationService) {
        this.qrTokenService = qrTokenService;
        this.qrCodeRepository = qrCodeRepository;
        this.tableRepository = tableRepository;
        this.sessionRepository = sessionRepository;
        this.verificationLogRepository = verificationLogRepository;
        this.settings = settings;
        this.notificationService = notificationService;
    }

    private static final class AttemptWindow {
        final long start;
        final AtomicInteger count;

        AttemptWindow(long start, int count) {
            this.start = start;
            this.count = new AtomicInteger(count);
        }
    }

    public record VerifyRequest(
            String tokenId, String window, String proof,
            BigDecimal latitude, BigDecimal longitude,
            String wifiSsid, String deviceFingerprint,
            String staffCode) {
    }

    public Map<String, Object> verify(VerifyRequest req, HttpServletRequest http) {
        String ip = clientIp(http);
        String ua = http.getHeader("User-Agent");
        String deviceKey = req.deviceFingerprint() != null && !req.deviceFingerprint().isBlank()
                ? req.deviceFingerprint() : sha(ip + "|" + ua);

        checkAttemptLimit(deviceKey, ip);

        QrCode qr = null;
        RestaurantTable table = null;
        try {
            qrTokenService.validateProof(req.tokenId(), req.window(), req.proof());
            qr = qrTokenService.requireActiveQr(req.tokenId());
            table = qrTokenService.requireOrderableTable(qr);

            if (!settings.qrOrderingEnabled()) {
                log(qr, table, null, "BLOCKED", "CONFIG", "QR ordering disabled globally", null, req.latitude(), req.longitude(), ip, ua, req, deviceKey);
                throw ApiException.badRequest("QR_ORDERING_DISABLED", "Table ordering is currently unavailable. Please ask our staff.");
            }

            // Fast path: existing active, verified session for this device on this table.
            LocalDateTime now = LocalDateTime.now();
            List<TableSession> active = sessionRepository.findByTableIdAndStatus(table.getId(), "ACTIVE");
            for (TableSession s : active) {
                if (s.getExpiresAt().isAfter(now) && deviceKey.equals(s.getDeviceFingerprint())) {
                    // Same verified device re-verifying: rotate the opaque session token and hand it
                    // back so the browser can continue using the session (stored hashed server-side).
                    String rotatedToken = qrTokenService.newTokenId() + qrTokenService.newTokenId();
                    s.setSessionTokenHash(AuthService.sha256(rotatedToken));
                    s.setLastActivityAt(now);
                    sessionRepository.save(s);
                    log(qr, table, s.getId(), "SUCCESS", "EXISTING_SESSION", "Reused active session", s.getDistanceMeters(), s.getCustomerLat(), s.getCustomerLng(), ip, ua, req, s.getDeviceFingerprint());
                    Map<String, Object> reusedResp = sessionResponse(s, table, true);
                    reusedResp.put("sessionToken", rotatedToken);
                    return reusedResp;
                }
            }

            // 3. GPS geofence (mandatory when enabled).
            BigDecimal distance = null;
            boolean locationOk = true;
            String locationReason = null;
            if (settings.qrGeofenceEnabled()) {
                if (req.latitude() == null || req.longitude() == null) {
                    locationOk = false;
                    locationReason = "Location is required to verify your presence in the restaurant.";
                } else {
                    distance = haversineMeters(settings.qrLatitude(), settings.qrLongitude(), req.latitude(), req.longitude());
                    int radius = settings.qrRadiusMeters();
                    if (distance.compareTo(BigDecimal.valueOf(radius)) > 0) {
                        locationOk = false;
                        locationReason = QrTokenService.ERROR_OUTSIDE;
                    }
                }
            }

            // 4. Wi-Fi SSID (when configured).
            boolean wifiOk = true;
            if (settings.qrRequireWifi()) {
                List<String> allowed = settings.qrAllowedSsids();
                wifiOk = req.wifiSsid() != null && allowed.stream().anyMatch(a -> a.equalsIgnoreCase(req.wifiSsid().trim()));
            }

            // 5. Staff code fallback: valid if the table session carries a matching staff code
            // OR the provided code matches a pending staff-issued verification code on the table.
            boolean staffFallbackOk = false;
            if (!locationOk || !wifiOk) {
                if (req.staffCode() != null && !req.staffCode().isBlank() && settings.qrAllowPinFallback()) {
                    staffFallbackOk = staffCodeValid(table, req.staffCode());
                }
                if (!staffFallbackOk) {
                    String method = !locationOk ? "GPS" : "WIFI";
                    String reason = !locationOk ? (locationReason != null ? locationReason : QrTokenService.ERROR_OUTSIDE)
                            : "Connect to the restaurant Wi-Fi to order at your table.";
                    log(qr, table, null, "DENIED", method, reason, distance, req.latitude(), req.longitude(), ip, ua, req, deviceKey);
                    throw ApiException.forbidden("QR_VERIFICATION_FAILED", reason);
                }
            }

            String method = staffFallbackOk ? "STAFF_CODE" : (settings.qrRequireWifi() && wifiOk ? "GPS_WIFI" : "GPS");

            // Create or extend active session bound to this device.
            TableSession session = new TableSession();
            session.setSessionRef("B9S-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase() + "-" + Integer.toString(secureRandom.nextInt(0xFFFF), 36).toUpperCase());
            String sessionToken = qrTokenService.newTokenId() + qrTokenService.newTokenId();
            session.setSessionTokenHash(AuthService.sha256(sessionToken));
            session.setTableId(table.getId());
            session.setQrCodeId(qr.getId());
            session.setStatus("ACTIVE");
            session.setVerificationMethod(method);
            session.setDeviceFingerprint(deviceKey);
            session.setCustomerLat(req.latitude());
            session.setCustomerLng(req.longitude());
            session.setDistanceMeters(distance);
            session.setIpAddress(ip);
            session.setUserAgent(ua != null && ua.length() > 255 ? ua.substring(0, 255) : ua);
            session.setGuestCount(1);
            session.setExpiresAt(now.plusMinutes(settings.qrSessionDurationMinutes()));
            session.setLastActivityAt(now);
            session = sessionRepository.save(session);

            log(qr, table, session.getId(), "SUCCESS", method, null, distance, req.latitude(), req.longitude(), ip, ua, req, deviceKey);

            Map<String, Object> resp = sessionResponse(session, table, false);
            resp.put("sessionToken", sessionToken); // returned once; stored hashed server-side
            return resp;
        } catch (ApiException ex) {
            if (qr != null && !"QR_VERIFICATION_FAILED".equals(ex.getErrorCode())) {
                // already logged in specific branches; log generic denials for observability
            }
            throw ex;
        }
    }

    private boolean staffCodeValid(RestaurantTable table, String code) {
        // Active sessions on this table may carry a staff-issued code hash.
        List<TableSession> active = sessionRepository.findByTableIdAndStatus(table.getId(), "ACTIVE");
        for (TableSession s : active) {
            if (s.getStaffCodeHash() != null && s.getExpiresAt().isAfter(LocalDateTime.now())
                    && QrTokenService.constantTimeEquals(s.getStaffCodeHash(), AuthService.sha256(code.trim()))) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Object> sessionResponse(TableSession s, RestaurantTable table, boolean reused) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessionRef", s.getSessionRef());
        m.put("tableId", table.getId());
        m.put("tableNumber", table.getTableNumber());
        m.put("tableName", table.getName());
        m.put("expiresAt", s.getExpiresAt().toString());
        m.put("verificationMethod", s.getVerificationMethod());
        m.put("reused", reused);
        return m;
    }

    private void log(QrCode qr, RestaurantTable table, Long sessionId, String result, String method, String reason,
                     BigDecimal distance, BigDecimal lat, BigDecimal lng, String ip, String ua,
                     VerifyRequest req, String fingerprint) {
        QrVerificationLog l = new QrVerificationLog();
        l.setQrCodeId(qr != null ? qr.getId() : null);
        l.setTableId(table != null ? table.getId() : null);
        l.setTokenId(req.tokenId());
        l.setSessionId(sessionId);
        l.setResult(result);
        l.setMethod(method);
        l.setReason(reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason);
        l.setDistanceMeters(distance);
        l.setCustomerLat(lat);
        l.setCustomerLng(lng);
        l.setIpAddress(ip);
        l.setUserAgent(ua != null && ua.length() > 255 ? ua.substring(0, 255) : ua);
        l.setDeviceFingerprint(fingerprint != null && fingerprint.length() > 128 ? fingerprint.substring(0, 128) : fingerprint);
        verificationLogRepository.save(l);
    }

    private void checkAttemptLimit(String deviceKey, String ip) {
        String key = deviceKey + "|" + ip;
        long now = System.currentTimeMillis();
        AttemptWindow w = attempts.compute(key, (k, existing) -> {
            if (existing == null || now - existing.start >= 60_000L) {
                return new AttemptWindow(now, 1);
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (w.count.get() > MAX_VERIFY_ATTEMPTS_PER_DEVICE) {
            throw ApiException.tooManyRequests("QR_RATE_LIMITED", "Too many verification attempts. Please wait a minute and try again.");
        }
        if (attempts.size() > 20_000) {
            attempts.entrySet().removeIf(e -> now - e.getValue().start >= 60_000L);
        }
    }

    /**
     * Haversine distance in metres between two lat/lng points.
     */
    public static BigDecimal haversineMeters(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
        double R = 6371000.0;
        double dLat = Math.toRadians(lat2.doubleValue() - lat1.doubleValue());
        double dLng = Math.toRadians(lng2.doubleValue() - lng1.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1.doubleValue())) * Math.cos(Math.toRadians(lat2.doubleValue()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return BigDecimal.valueOf(R * c).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Staff action: issue a 4-digit table code for the table's active session so a guest whose
     * GPS is unavailable (indoor accuracy / denied permission) can be verified in person.
     */
    @Transactional
    public Map<String, Object> issueStaffCode(Long tableId, Long staffUserId) {
        TableSession session = sessionRepository.findFirstByTableIdAndStatusOrderByCreatedAtDesc(tableId, "ACTIVE")
                .orElseGet(() -> {
                    TableSession s = new TableSession();
                    s.setSessionRef("B9S-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase());
                    String tok = qrTokenService.newTokenId() + qrTokenService.newTokenId();
                    s.setSessionTokenHash(AuthService.sha256(tok));
                    s.setTableId(tableId);
                    s.setStatus("ACTIVE");
                    s.setVerificationMethod("STAFF_CODE");
                    s.setGuestCount(1);
                    s.setExpiresAt(LocalDateTime.now().plusMinutes(settings.qrSessionDurationMinutes()));
                    s.setLastActivityAt(LocalDateTime.now());
                    return s;
                });
        String code = String.format("%04d", secureRandom.nextInt(10000));
        session.setStaffCodeHash(AuthService.sha256(code));
        session.setLastActivityAt(LocalDateTime.now());
        sessionRepository.save(session);
        return Map.of("code", code, "tableId", tableId, "expiresAt", session.getExpiresAt().toString(),
                "message", "Share this code with the guest. It is valid for this table's session only.");
    }

    public static boolean sessionValid(TableSession s) {
        if (s == null) return false;
        if (!"ACTIVE".equals(s.getStatus())) return false;
        return s.getExpiresAt() != null && s.getExpiresAt().isAfter(LocalDateTime.now());
    }

    public static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return http.getRemoteAddr();
    }

    private static String sha(String s) {
        return AuthService.sha256(s == null ? "" : s);
    }

    /** Closes expired sessions periodically (called by scheduler). */
    @Transactional
    public int expireStaleSessions() {
        int count = 0;
        for (TableSession s : sessionRepository.findByStatusAndExpiresAtBefore("ACTIVE", LocalDateTime.now())) {
            s.setStatus("EXPIRED");
            s.setClosedAt(LocalDateTime.now());
            s.setCloseReason("AUTO_EXPIRED");
            sessionRepository.save(s);
            count++;
        }
        return count;
    }
}

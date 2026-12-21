package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.QrCode;
import com.b9lounge.entity.RestaurantTable;
import com.b9lounge.repository.QrCodeRepository;
import com.b9lounge.repository.RestaurantTableRepository;
import com.b9lounge.security.service.AuthService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * QR token security.
 *
 * The printed table QR encodes ONLY an opaque public token id (never a database id):
 *     https://<host>/order/scan?t=<tokenId>
 * The token id maps server-side to a qr_codes row holding a secret salt. Rotating proof
 * tokens are derived as HMAC-SHA256(secretSalt, tokenId + ":" + epochWindow) where
 * epochWindow = floor(unixSeconds / windowSeconds). The window (default 30s) means a
 * photographed/shared token becomes useless once the window expires. Proofs are verified
 * ONLY on the backend.
 */
@Service
public class QrTokenService {

    public static final String ERROR_OUTSIDE = "You're outside THE B9 LOUNGE. Table ordering is available only inside the restaurant.";

    private static final int WINDOW_SECONDS = 30;
    private static final int ACCEPTED_WINDOWS = 2; // current + previous (clock skew)

    private final QrCodeRepository qrCodeRepository;
    private final RestaurantTableRepository tableRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public QrTokenService(QrCodeRepository qrCodeRepository, RestaurantTableRepository tableRepository) {
        this.qrCodeRepository = qrCodeRepository;
        this.tableRepository = tableRepository;
    }

    private static String hmac(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC failure", e);
        }
    }

    private static long currentWindow() {
        return Instant.now().getEpochSecond() / WINDOW_SECONDS;
    }

    /** Deterministic per-window proof for a given QR code secret. */
    public String proofFor(QrCode qr, long window) {
        return hmac(qr.getSecretSalt(), qr.getTokenId() + ":" + window);
    }

    /** Proof bundle handed to the customer's browser after scan; expires quickly. */
    public ProofBundle issueProof(QrCode qr) {
        long window = currentWindow();
        long expiresAt = (window + ACCEPTED_WINDOWS) * WINDOW_SECONDS;
        return new ProofBundle(qr.getTokenId(), String.valueOf(window), proofFor(qr, window), expiresAt);
    }

    /** Validates a proof bundle against the stored QR secret. Returns the matching window or throws. */
    public void validateProof(String tokenId, String windowStr, String proof) {
        QrCode qr = qrCodeRepository.findByTokenId(tokenId)
                .orElseThrow(() -> ApiException.badRequest("QR_INVALID", "This QR code is not recognised."));
        if (!"ACTIVE".equals(qr.getStatus())) {
            throw ApiException.badRequest("QR_INACTIVE", "This QR code is no longer active. Please ask our staff for assistance.");
        }
        if (qr.getExpiresAt() != null && qr.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            throw ApiException.badRequest("QR_EXPIRED", "This QR code has expired. Please ask our staff for assistance.");
        }
        long window;
        try {
            window = Long.parseLong(windowStr);
        } catch (Exception e) {
            throw ApiException.badRequest("QR_INVALID", "This QR code is not recognised.");
        }
        long now = currentWindow();
        if (window > now || window < now - ACCEPTED_WINDOWS) {
            throw ApiException.badRequest("QR_TOKEN_EXPIRED", "Your table QR session has expired. Please scan the QR code again.");
        }
        String expected = proofFor(qr, window);
        if (!constantTimeEquals(expected, proof)) {
            throw ApiException.badRequest("QR_INVALID", "This QR code is not valid for ordering. Please scan the QR code at your table again.");
        }
    }

    public QrCode requireActiveQr(String tokenId) {
        QrCode qr = qrCodeRepository.findByTokenId(tokenId)
                .orElseThrow(() -> ApiException.badRequest("QR_INVALID", "This QR code is not recognised."));
        if (!"ACTIVE".equals(qr.getStatus())) {
            throw ApiException.badRequest("QR_INACTIVE", "This QR code is no longer active.");
        }
        return qr;
    }

    /** Resolves table for a QR code, blocking merged/inactive tables. */
    public RestaurantTable requireOrderableTable(QrCode qr) {
        RestaurantTable table = tableRepository.findById(qr.getTableId())
                .orElseThrow(() -> ApiException.badRequest("QR_INVALID", "This QR code is not linked to a table."));
        if (!Boolean.TRUE.equals(table.getIsActive())) {
            throw ApiException.badRequest("TABLE_INACTIVE", "This table is not currently available for ordering.");
        }
        if (!Boolean.TRUE.equals(table.getQrOrderingEnabled())) {
            throw ApiException.badRequest("QR_ORDERING_DISABLED", "QR ordering is disabled for this table. Please ask our staff for assistance.");
        }
        if (table.getMergedIntoTableId() != null) {
            // Merged tables order against the primary table.
            return tableRepository.findById(table.getMergedIntoTableId()).orElse(table);
        }
        return table;
    }

    @Transactional
    public QrCode rotateSecret(QrCode qr) {
        qr.setSecretSalt(newSecret());
        qr.setTokenGeneration((qr.getTokenGeneration() == null ? 1L : qr.getTokenGeneration()) + 1);
        return qrCodeRepository.save(qr);
    }

    public String newSecret() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String newTokenId() {
        byte[] bytes = new byte[18];
        secureRandom.nextBytes(bytes);
        String base = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).replace("-", "").replace("_", "");
        return "b9" + base.substring(0, Math.min(base.length(), 24)).toLowerCase();
    }

    public String hashToken(String raw) {
        return AuthService.sha256(raw);
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        if (x.length != y.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < x.length; i++) {
            diff |= x[i] ^ y[i];
        }
        return diff == 0;
    }

    public record ProofBundle(String tokenId, String window, String proof, long expiresAtEpochSeconds) {
    }
}

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "table_sessions")
public class TableSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "session_ref")
    private String sessionRef;
    @Column(name = "session_token_hash")
    private String sessionTokenHash;
    @Column(name = "table_id")
    private Long tableId;
    @Column(name = "qr_code_id")
    private Long qrCodeId;
    @Column(name = "reservation_id")
    private Long reservationId;
    @Column(name = "status")
    private String status = "ACTIVE";
    @Column(name = "verification_method")
    private String verificationMethod = "GPS";
    @Column(name = "device_fingerprint")
    private String deviceFingerprint;
    @Column(name = "staff_code_hash")
    private String staffCodeHash;
    @Column(name = "customer_lat")
    private java.math.BigDecimal customerLat;
    @Column(name = "customer_lng")
    private java.math.BigDecimal customerLng;
    @Column(name = "distance_meters")
    private java.math.BigDecimal distanceMeters;
    @Column(name = "ip_address")
    private String ipAddress;
    @Column(name = "user_agent")
    private String userAgent;
    @Column(name = "guest_count")
    private Integer guestCount = 1;
    @Column(name = "expires_at")
    private java.time.LocalDateTime expiresAt;
    @Column(name = "last_activity_at")
    private java.time.LocalDateTime lastActivityAt;
    @Column(name = "closed_at")
    private java.time.LocalDateTime closedAt;
    @Column(name = "closed_by")
    private Long closedBy;
    @Column(name = "close_reason")
    private String closeReason;
    @Column(name = "created_at", updatable = false)
    private java.time.LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public String getSessionRef() {
        return sessionRef;
    }

    public void setSessionRef(String sessionRef) {
        this.sessionRef = sessionRef;
    }
    public String getSessionTokenHash() {
        return sessionTokenHash;
    }

    public void setSessionTokenHash(String sessionTokenHash) {
        this.sessionTokenHash = sessionTokenHash;
    }
    public Long getTableId() {
        return tableId;
    }

    public void setTableId(Long tableId) {
        this.tableId = tableId;
    }
    public Long getQrCodeId() {
        return qrCodeId;
    }

    public void setQrCodeId(Long qrCodeId) {
        this.qrCodeId = qrCodeId;
    }
    public Long getReservationId() {
        return reservationId;
    }

    public void setReservationId(Long reservationId) {
        this.reservationId = reservationId;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getVerificationMethod() {
        return verificationMethod;
    }

    public void setVerificationMethod(String verificationMethod) {
        this.verificationMethod = verificationMethod;
    }
    public String getDeviceFingerprint() {
        return deviceFingerprint;
    }

    public void setDeviceFingerprint(String deviceFingerprint) {
        this.deviceFingerprint = deviceFingerprint;
    }

    public String getStaffCodeHash() {
        return staffCodeHash;
    }

    public void setStaffCodeHash(String staffCodeHash) {
        this.staffCodeHash = staffCodeHash;
    }
    public java.math.BigDecimal getCustomerLat() {
        return customerLat;
    }

    public void setCustomerLat(java.math.BigDecimal customerLat) {
        this.customerLat = customerLat;
    }
    public java.math.BigDecimal getCustomerLng() {
        return customerLng;
    }

    public void setCustomerLng(java.math.BigDecimal customerLng) {
        this.customerLng = customerLng;
    }
    public java.math.BigDecimal getDistanceMeters() {
        return distanceMeters;
    }

    public void setDistanceMeters(java.math.BigDecimal distanceMeters) {
        this.distanceMeters = distanceMeters;
    }
    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }
    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }
    public Integer getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(Integer guestCount) {
        this.guestCount = guestCount;
    }
    public java.time.LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(java.time.LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
    public java.time.LocalDateTime getLastActivityAt() {
        return lastActivityAt;
    }

    public void setLastActivityAt(java.time.LocalDateTime lastActivityAt) {
        this.lastActivityAt = lastActivityAt;
    }
    public java.time.LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(java.time.LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }
    public Long getClosedBy() {
        return closedBy;
    }

    public void setClosedBy(Long closedBy) {
        this.closedBy = closedBy;
    }
    public String getCloseReason() {
        return closeReason;
    }

    public void setCloseReason(String closeReason) {
        this.closeReason = closeReason;
    }
    public java.time.LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(java.time.LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
    }
}

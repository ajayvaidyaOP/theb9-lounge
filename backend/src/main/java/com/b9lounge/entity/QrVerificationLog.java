package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "qr_verification_logs")
public class QrVerificationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "qr_code_id")
    private Long qrCodeId;
    @Column(name = "table_id")
    private Long tableId;
    @Column(name = "token_id")
    private String tokenId;
    @Column(name = "session_id")
    private Long sessionId;
    @Column(name = "result")
    private String result;
    @Column(name = "method")
    private String method;
    @Column(name = "reason")
    private String reason;
    @Column(name = "distance_meters")
    private java.math.BigDecimal distanceMeters;
    @Column(name = "customer_lat")
    private java.math.BigDecimal customerLat;
    @Column(name = "customer_lng")
    private java.math.BigDecimal customerLng;
    @Column(name = "ip_address")
    private String ipAddress;
    @Column(name = "user_agent")
    private String userAgent;
    @Column(name = "device_fingerprint")
    private String deviceFingerprint;
    @Column(name = "created_at", updatable = false)
    private java.time.LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getQrCodeId() {
        return qrCodeId;
    }

    public void setQrCodeId(Long qrCodeId) {
        this.qrCodeId = qrCodeId;
    }
    public Long getTableId() {
        return tableId;
    }

    public void setTableId(Long tableId) {
        this.tableId = tableId;
    }
    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }
    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }
    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }
    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }
    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
    public java.math.BigDecimal getDistanceMeters() {
        return distanceMeters;
    }

    public void setDistanceMeters(java.math.BigDecimal distanceMeters) {
        this.distanceMeters = distanceMeters;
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
    public String getDeviceFingerprint() {
        return deviceFingerprint;
    }

    public void setDeviceFingerprint(String deviceFingerprint) {
        this.deviceFingerprint = deviceFingerprint;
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

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "qr_codes")
public class QrCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "table_id")
    private Long tableId;
    @Column(name = "token_id")
    private String tokenId;
    @Column(name = "version")
    private Integer version = 1;
    @Column(name = "secret_salt")
    private String secretSalt;
    @Column(name = "token_generation")
    private Long tokenGeneration = 1L;
    @Column(name = "status")
    private String status = "ACTIVE";
    @Column(name = "label")
    private String label;
    @Column(name = "generated_by")
    private Long generatedBy;
    @Column(name = "expires_at")
    private java.time.LocalDateTime expiresAt;
    @Column(name = "revoked_at")
    private java.time.LocalDateTime revokedAt;
    @Column(name = "revoked_by")
    private Long revokedBy;
    @Column(name = "created_at", updatable = false)
    private java.time.LocalDateTime createdAt;
    @Column(name = "updated_at")
    private java.time.LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
    public String getSecretSalt() {
        return secretSalt;
    }

    public void setSecretSalt(String secretSalt) {
        this.secretSalt = secretSalt;
    }

    public Long getTokenGeneration() {
        return tokenGeneration;
    }

    public void setTokenGeneration(Long tokenGeneration) {
        this.tokenGeneration = tokenGeneration;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
    public Long getGeneratedBy() {
        return generatedBy;
    }

    public void setGeneratedBy(Long generatedBy) {
        this.generatedBy = generatedBy;
    }
    public java.time.LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(java.time.LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
    public java.time.LocalDateTime getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(java.time.LocalDateTime revokedAt) {
        this.revokedAt = revokedAt;
    }
    public Long getRevokedBy() {
        return revokedBy;
    }

    public void setRevokedBy(Long revokedBy) {
        this.revokedBy = revokedBy;
    }
    public java.time.LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(java.time.LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    public java.time.LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(java.time.LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

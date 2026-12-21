package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "waitlists")
public class Waitlist {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "mobile")
    private String mobile;
    @Column(name = "party_size")
    private Integer partySize = 2;
    @Column(name = "queued_at")
    private java.time.LocalDateTime queuedAt;
    @Column(name = "estimated_wait_minutes")
    private Integer estimatedWaitMinutes = 15;
    @Column(name = "status")
    private String status = "WAITING";
    @Column(name = "preferred_section_id")
    private Long preferredSectionId;
    @Column(name = "notes")
    private String notes;
    @Column(name = "seated_table_id")
    private Long seatedTableId;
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
    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }
    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }
    public Integer getPartySize() {
        return partySize;
    }

    public void setPartySize(Integer partySize) {
        this.partySize = partySize;
    }
    public java.time.LocalDateTime getQueuedAt() {
        return queuedAt;
    }

    public void setQueuedAt(java.time.LocalDateTime queuedAt) {
        this.queuedAt = queuedAt;
    }
    public Integer getEstimatedWaitMinutes() {
        return estimatedWaitMinutes;
    }

    public void setEstimatedWaitMinutes(Integer estimatedWaitMinutes) {
        this.estimatedWaitMinutes = estimatedWaitMinutes;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public Long getPreferredSectionId() {
        return preferredSectionId;
    }

    public void setPreferredSectionId(Long preferredSectionId) {
        this.preferredSectionId = preferredSectionId;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public Long getSeatedTableId() {
        return seatedTableId;
    }

    public void setSeatedTableId(Long seatedTableId) {
        this.seatedTableId = seatedTableId;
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

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance")
public class Attendance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "work_date")
    private java.time.LocalDate workDate;
    @Column(name = "check_in_at")
    private java.time.LocalDateTime checkInAt;
    @Column(name = "check_out_at")
    private java.time.LocalDateTime checkOutAt;
    @Column(name = "status")
    private String status = "PRESENT";
    @Column(name = "worked_minutes")
    private Integer workedMinutes = 0;
    @Column(name = "notes")
    private String notes;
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
    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public java.time.LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(java.time.LocalDate workDate) {
        this.workDate = workDate;
    }
    public java.time.LocalDateTime getCheckInAt() {
        return checkInAt;
    }

    public void setCheckInAt(java.time.LocalDateTime checkInAt) {
        this.checkInAt = checkInAt;
    }
    public java.time.LocalDateTime getCheckOutAt() {
        return checkOutAt;
    }

    public void setCheckOutAt(java.time.LocalDateTime checkOutAt) {
        this.checkOutAt = checkOutAt;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public Integer getWorkedMinutes() {
        return workedMinutes;
    }

    public void setWorkedMinutes(Integer workedMinutes) {
        this.workedMinutes = workedMinutes;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

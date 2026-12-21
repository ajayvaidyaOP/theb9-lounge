package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "staff_shift_assignments")
public class StaffShiftAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "shift_id")
    private Long shiftId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "assigned_role")
    private String assignedRole;
    @Column(name = "section_id")
    private Long sectionId;
    @Column(name = "is_checked_in")
    private Boolean isCheckedIn = false;
    @Column(name = "checked_in_at")
    private java.time.LocalDateTime checkedInAt;
    @Column(name = "checked_out_at")
    private java.time.LocalDateTime checkedOutAt;
    @Column(name = "created_at", updatable = false)
    private java.time.LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getShiftId() {
        return shiftId;
    }

    public void setShiftId(Long shiftId) {
        this.shiftId = shiftId;
    }
    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getAssignedRole() {
        return assignedRole;
    }

    public void setAssignedRole(String assignedRole) {
        this.assignedRole = assignedRole;
    }
    public Long getSectionId() {
        return sectionId;
    }

    public void setSectionId(Long sectionId) {
        this.sectionId = sectionId;
    }
    public Boolean getIsCheckedIn() {
        return isCheckedIn;
    }

    public void setIsCheckedIn(Boolean isCheckedIn) {
        this.isCheckedIn = isCheckedIn;
    }
    public java.time.LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(java.time.LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }
    public java.time.LocalDateTime getCheckedOutAt() {
        return checkedOutAt;
    }

    public void setCheckedOutAt(java.time.LocalDateTime checkedOutAt) {
        this.checkedOutAt = checkedOutAt;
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

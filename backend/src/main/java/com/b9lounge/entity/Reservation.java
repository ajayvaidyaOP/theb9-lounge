package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "reservations")
public class Reservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "reference_number")
    private String referenceNumber;
    @Column(name = "customer_id")
    private Long customerId;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "mobile")
    private String mobile;
    @Column(name = "email")
    private String email;
    @Column(name = "reservation_date")
    private java.time.LocalDate reservationDate;
    @Column(name = "start_time")
    private java.time.LocalDateTime startTime;
    @Column(name = "end_time")
    private java.time.LocalDateTime endTime;
    @Column(name = "slot_label")
    private String slotLabel;
    @Column(name = "guest_count")
    private Integer guestCount = 2;
    @Column(name = "section_id")
    private Long sectionId;
    @Column(name = "table_id")
    private Long tableId;
    @Column(name = "occasion")
    private String occasion;
    @Column(name = "special_requests")
    private String specialRequests;
    @Column(name = "booking_notes")
    private String bookingNotes;
    @Column(name = "status")
    private String status = "PENDING";
    @Column(name = "source")
    private String source = "STAFF";
    @Column(name = "deposit_required")
    private Boolean depositRequired = false;
    @Column(name = "deposit_amount")
    private java.math.BigDecimal depositAmount = new java.math.BigDecimal("0.00");
    @Column(name = "deposit_paid")
    private java.math.BigDecimal depositPaid = new java.math.BigDecimal("0.00");
    @Column(name = "deposit_status")
    private String depositStatus = "NOT_REQUIRED";
    @Column(name = "checked_in_at")
    private java.time.LocalDateTime checkedInAt;
    @Column(name = "seated_at")
    private java.time.LocalDateTime seatedAt;
    @Column(name = "completed_at")
    private java.time.LocalDateTime completedAt;
    @Column(name = "cancelled_at")
    private java.time.LocalDateTime cancelledAt;
    @Column(name = "cancellation_reason")
    private String cancellationReason;
    @Column(name = "cancelled_by")
    private Long cancelledBy;
    @Column(name = "no_show_marked_at")
    private java.time.LocalDateTime noShowMarkedAt;
    @Column(name = "confirmed_by")
    private Long confirmedBy;
    @Column(name = "created_by")
    private Long createdBy;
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
    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }
    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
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
    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
    public java.time.LocalDate getReservationDate() {
        return reservationDate;
    }

    public void setReservationDate(java.time.LocalDate reservationDate) {
        this.reservationDate = reservationDate;
    }
    public java.time.LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(java.time.LocalDateTime startTime) {
        this.startTime = startTime;
    }
    public java.time.LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(java.time.LocalDateTime endTime) {
        this.endTime = endTime;
    }
    public String getSlotLabel() {
        return slotLabel;
    }

    public void setSlotLabel(String slotLabel) {
        this.slotLabel = slotLabel;
    }
    public Integer getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(Integer guestCount) {
        this.guestCount = guestCount;
    }
    public Long getSectionId() {
        return sectionId;
    }

    public void setSectionId(Long sectionId) {
        this.sectionId = sectionId;
    }
    public Long getTableId() {
        return tableId;
    }

    public void setTableId(Long tableId) {
        this.tableId = tableId;
    }
    public String getOccasion() {
        return occasion;
    }

    public void setOccasion(String occasion) {
        this.occasion = occasion;
    }
    public String getSpecialRequests() {
        return specialRequests;
    }

    public void setSpecialRequests(String specialRequests) {
        this.specialRequests = specialRequests;
    }
    public String getBookingNotes() {
        return bookingNotes;
    }

    public void setBookingNotes(String bookingNotes) {
        this.bookingNotes = bookingNotes;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }
    public Boolean getDepositRequired() {
        return depositRequired;
    }

    public void setDepositRequired(Boolean depositRequired) {
        this.depositRequired = depositRequired;
    }
    public java.math.BigDecimal getDepositAmount() {
        return depositAmount;
    }

    public void setDepositAmount(java.math.BigDecimal depositAmount) {
        this.depositAmount = depositAmount;
    }
    public java.math.BigDecimal getDepositPaid() {
        return depositPaid;
    }

    public void setDepositPaid(java.math.BigDecimal depositPaid) {
        this.depositPaid = depositPaid;
    }
    public String getDepositStatus() {
        return depositStatus;
    }

    public void setDepositStatus(String depositStatus) {
        this.depositStatus = depositStatus;
    }
    public java.time.LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(java.time.LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }
    public java.time.LocalDateTime getSeatedAt() {
        return seatedAt;
    }

    public void setSeatedAt(java.time.LocalDateTime seatedAt) {
        this.seatedAt = seatedAt;
    }
    public java.time.LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(java.time.LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
    public java.time.LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(java.time.LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }
    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }
    public Long getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(Long cancelledBy) {
        this.cancelledBy = cancelledBy;
    }
    public java.time.LocalDateTime getNoShowMarkedAt() {
        return noShowMarkedAt;
    }

    public void setNoShowMarkedAt(java.time.LocalDateTime noShowMarkedAt) {
        this.noShowMarkedAt = noShowMarkedAt;
    }
    public Long getConfirmedBy() {
        return confirmedBy;
    }

    public void setConfirmedBy(Long confirmedBy) {
        this.confirmedBy = confirmedBy;
    }
    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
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

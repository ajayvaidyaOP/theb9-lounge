package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bar_tickets")
public class BarTicket {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "order_id")
    private Long orderId;
    @Column(name = "ticket_number")
    private String ticketNumber;
    @Column(name = "order_number")
    private String orderNumber;
    @Column(name = "table_number")
    private String tableNumber;
    @Column(name = "status")
    private String status = "NEW";
    @Column(name = "priority")
    private String priority = "NORMAL";
    @Column(name = "bartender_id")
    private Long bartenderId;
    @Column(name = "age_verified_by")
    private Long ageVerifiedBy;
    @Column(name = "age_verified_at")
    private java.time.LocalDateTime ageVerifiedAt;
    @Column(name = "notes")
    private String notes;
    @Column(name = "started_at")
    private java.time.LocalDateTime startedAt;
    @Column(name = "ready_at")
    private java.time.LocalDateTime readyAt;
    @Column(name = "completed_at")
    private java.time.LocalDateTime completedAt;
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
    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }
    public String getTicketNumber() {
        return ticketNumber;
    }

    public void setTicketNumber(String ticketNumber) {
        this.ticketNumber = ticketNumber;
    }
    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }
    public String getTableNumber() {
        return tableNumber;
    }

    public void setTableNumber(String tableNumber) {
        this.tableNumber = tableNumber;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }
    public Long getBartenderId() {
        return bartenderId;
    }

    public void setBartenderId(Long bartenderId) {
        this.bartenderId = bartenderId;
    }
    public Long getAgeVerifiedBy() {
        return ageVerifiedBy;
    }

    public void setAgeVerifiedBy(Long ageVerifiedBy) {
        this.ageVerifiedBy = ageVerifiedBy;
    }
    public java.time.LocalDateTime getAgeVerifiedAt() {
        return ageVerifiedAt;
    }

    public void setAgeVerifiedAt(java.time.LocalDateTime ageVerifiedAt) {
        this.ageVerifiedAt = ageVerifiedAt;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public java.time.LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(java.time.LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }
    public java.time.LocalDateTime getReadyAt() {
        return readyAt;
    }

    public void setReadyAt(java.time.LocalDateTime readyAt) {
        this.readyAt = readyAt;
    }
    public java.time.LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(java.time.LocalDateTime completedAt) {
        this.completedAt = completedAt;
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

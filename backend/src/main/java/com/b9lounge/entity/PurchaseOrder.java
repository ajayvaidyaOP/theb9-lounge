package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "po_number")
    private String poNumber;
    @Column(name = "supplier_id")
    private Long supplierId;
    @Column(name = "status")
    private String status = "DRAFT";
    @Column(name = "order_date")
    private java.time.LocalDate orderDate;
    @Column(name = "expected_date")
    private java.time.LocalDate expectedDate;
    @Column(name = "subtotal")
    private java.math.BigDecimal subtotal = new java.math.BigDecimal("0.00");
    @Column(name = "tax_amount")
    private java.math.BigDecimal taxAmount = new java.math.BigDecimal("0.00");
    @Column(name = "total_amount")
    private java.math.BigDecimal totalAmount = new java.math.BigDecimal("0.00");
    @Column(name = "paid_amount")
    private java.math.BigDecimal paidAmount = new java.math.BigDecimal("0.00");
    @Column(name = "notes")
    private String notes;
    @Column(name = "created_by")
    private Long createdBy;
    @Column(name = "approved_by")
    private Long approvedBy;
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
    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }
    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public java.time.LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(java.time.LocalDate orderDate) {
        this.orderDate = orderDate;
    }
    public java.time.LocalDate getExpectedDate() {
        return expectedDate;
    }

    public void setExpectedDate(java.time.LocalDate expectedDate) {
        this.expectedDate = expectedDate;
    }
    public java.math.BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(java.math.BigDecimal subtotal) {
        this.subtotal = subtotal;
    }
    public java.math.BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(java.math.BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }
    public java.math.BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(java.math.BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }
    public java.math.BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(java.math.BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }
    public Long getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy) {
        this.approvedBy = approvedBy;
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

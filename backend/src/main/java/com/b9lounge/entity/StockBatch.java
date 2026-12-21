package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_batches")
public class StockBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "inventory_item_id")
    private Long inventoryItemId;
    @Column(name = "batch_number")
    private String batchNumber;
    @Column(name = "quantity_received")
    private java.math.BigDecimal quantityReceived;
    @Column(name = "quantity_remaining")
    private java.math.BigDecimal quantityRemaining;
    @Column(name = "unit_cost")
    private java.math.BigDecimal unitCost = new java.math.BigDecimal("0.00");
    @Column(name = "expiry_date")
    private java.time.LocalDate expiryDate;
    @Column(name = "supplier_id")
    private Long supplierId;
    @Column(name = "received_at")
    private java.time.LocalDateTime receivedAt;
    @Column(name = "created_at", updatable = false)
    private java.time.LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(Long inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }
    public String getBatchNumber() {
        return batchNumber;
    }

    public void setBatchNumber(String batchNumber) {
        this.batchNumber = batchNumber;
    }
    public java.math.BigDecimal getQuantityReceived() {
        return quantityReceived;
    }

    public void setQuantityReceived(java.math.BigDecimal quantityReceived) {
        this.quantityReceived = quantityReceived;
    }
    public java.math.BigDecimal getQuantityRemaining() {
        return quantityRemaining;
    }

    public void setQuantityRemaining(java.math.BigDecimal quantityRemaining) {
        this.quantityRemaining = quantityRemaining;
    }
    public java.math.BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(java.math.BigDecimal unitCost) {
        this.unitCost = unitCost;
    }
    public java.time.LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(java.time.LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }
    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }
    public java.time.LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(java.time.LocalDateTime receivedAt) {
        this.receivedAt = receivedAt;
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

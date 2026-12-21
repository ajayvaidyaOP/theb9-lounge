package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "sku")
    private String sku;
    @Column(name = "name")
    private String name;
    @Column(name = "category")
    private String category = "FOOD_INGREDIENT";
    @Column(name = "storage_area")
    private String storageArea = "KITCHEN";
    @Column(name = "unit")
    private String unit = "PIECE";
    @Column(name = "current_stock")
    private java.math.BigDecimal currentStock = new java.math.BigDecimal("0.000");
    @Column(name = "reorder_level")
    private java.math.BigDecimal reorderLevel = new java.math.BigDecimal("0.000");
    @Column(name = "unit_cost")
    private java.math.BigDecimal unitCost = new java.math.BigDecimal("0.00");
    @Column(name = "is_active")
    private Boolean isActive = true;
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
    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }
    public String getStorageArea() {
        return storageArea;
    }

    public void setStorageArea(String storageArea) {
        this.storageArea = storageArea;
    }
    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }
    public java.math.BigDecimal getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(java.math.BigDecimal currentStock) {
        this.currentStock = currentStock;
    }
    public java.math.BigDecimal getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(java.math.BigDecimal reorderLevel) {
        this.reorderLevel = reorderLevel;
    }
    public java.math.BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(java.math.BigDecimal unitCost) {
        this.unitCost = unitCost;
    }
    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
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

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "restaurant_tables")
public class RestaurantTable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "table_number")
    private String tableNumber;
    @Column(name = "name")
    private String name;
    @Column(name = "capacity")
    private Integer capacity = 4;
    @Column(name = "min_capacity")
    private Integer minCapacity = 1;
    @Column(name = "floor_id")
    private Long floorId;
    @Column(name = "section_id")
    private Long sectionId;
    @Column(name = "table_type")
    private String tableType = "STANDARD";
    @Column(name = "status")
    private String status = "AVAILABLE";
    @Column(name = "pos_x")
    private Integer posX = 0;
    @Column(name = "pos_y")
    private Integer posY = 0;
    @Column(name = "shape")
    private String shape = "SQUARE";
    @Column(name = "assigned_waiter_id")
    private Long assignedWaiterId;
    @Column(name = "merged_into_table_id")
    private Long mergedIntoTableId;
    @Column(name = "qr_ordering_enabled")
    private Boolean qrOrderingEnabled = true;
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
    public String getTableNumber() {
        return tableNumber;
    }

    public void setTableNumber(String tableNumber) {
        this.tableNumber = tableNumber;
    }
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }
    public Integer getMinCapacity() {
        return minCapacity;
    }

    public void setMinCapacity(Integer minCapacity) {
        this.minCapacity = minCapacity;
    }
    public Long getFloorId() {
        return floorId;
    }

    public void setFloorId(Long floorId) {
        this.floorId = floorId;
    }
    public Long getSectionId() {
        return sectionId;
    }

    public void setSectionId(Long sectionId) {
        this.sectionId = sectionId;
    }
    public String getTableType() {
        return tableType;
    }

    public void setTableType(String tableType) {
        this.tableType = tableType;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public Integer getPosX() {
        return posX;
    }

    public void setPosX(Integer posX) {
        this.posX = posX;
    }
    public Integer getPosY() {
        return posY;
    }

    public void setPosY(Integer posY) {
        this.posY = posY;
    }
    public String getShape() {
        return shape;
    }

    public void setShape(String shape) {
        this.shape = shape;
    }
    public Long getAssignedWaiterId() {
        return assignedWaiterId;
    }

    public void setAssignedWaiterId(Long assignedWaiterId) {
        this.assignedWaiterId = assignedWaiterId;
    }
    public Long getMergedIntoTableId() {
        return mergedIntoTableId;
    }

    public void setMergedIntoTableId(Long mergedIntoTableId) {
        this.mergedIntoTableId = mergedIntoTableId;
    }
    public Boolean getQrOrderingEnabled() {
        return qrOrderingEnabled;
    }

    public void setQrOrderingEnabled(Boolean qrOrderingEnabled) {
        this.qrOrderingEnabled = qrOrderingEnabled;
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

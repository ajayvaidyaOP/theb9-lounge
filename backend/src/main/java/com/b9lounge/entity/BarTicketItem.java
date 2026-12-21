package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bar_ticket_items")
public class BarTicketItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "ticket_id")
    private Long ticketId;
    @Column(name = "order_item_id")
    private Long orderItemId;
    @Column(name = "item_name")
    private String itemName;
    @Column(name = "quantity")
    private Integer quantity = 1;
    @Column(name = "modifiers")
    private String modifiers;
    @Column(name = "ice_preference")
    private String icePreference;
    @Column(name = "glass_preference")
    private String glassPreference;
    @Column(name = "special_instructions")
    private String specialInstructions;
    @Column(name = "status")
    private String status = "NEW";
    @Column(name = "completed_at")
    private java.time.LocalDateTime completedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getTicketId() {
        return ticketId;
    }

    public void setTicketId(Long ticketId) {
        this.ticketId = ticketId;
    }
    public Long getOrderItemId() {
        return orderItemId;
    }

    public void setOrderItemId(Long orderItemId) {
        this.orderItemId = orderItemId;
    }
    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }
    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
    public String getModifiers() {
        return modifiers;
    }

    public void setModifiers(String modifiers) {
        this.modifiers = modifiers;
    }
    public String getIcePreference() {
        return icePreference;
    }

    public void setIcePreference(String icePreference) {
        this.icePreference = icePreference;
    }
    public String getGlassPreference() {
        return glassPreference;
    }

    public void setGlassPreference(String glassPreference) {
        this.glassPreference = glassPreference;
    }
    public String getSpecialInstructions() {
        return specialInstructions;
    }

    public void setSpecialInstructions(String specialInstructions) {
        this.specialInstructions = specialInstructions;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public java.time.LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(java.time.LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}

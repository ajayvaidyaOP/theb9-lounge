package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "purchase_order_items")
public class PurchaseOrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "purchase_order_id")
    private Long purchaseOrderId;
    @Column(name = "inventory_item_id")
    private Long inventoryItemId;
    @Column(name = "item_name")
    private String itemName;
    @Column(name = "quantity")
    private java.math.BigDecimal quantity;
    @Column(name = "unit")
    private String unit = "PIECE";
    @Column(name = "unit_price")
    private java.math.BigDecimal unitPrice;
    @Column(name = "tax_percent")
    private java.math.BigDecimal taxPercent = new java.math.BigDecimal("0.00");
    @Column(name = "line_total")
    private java.math.BigDecimal lineTotal;
    @Column(name = "received_quantity")
    private java.math.BigDecimal receivedQuantity = new java.math.BigDecimal("0.000");

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getPurchaseOrderId() {
        return purchaseOrderId;
    }

    public void setPurchaseOrderId(Long purchaseOrderId) {
        this.purchaseOrderId = purchaseOrderId;
    }
    public Long getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(Long inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }
    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }
    public java.math.BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(java.math.BigDecimal quantity) {
        this.quantity = quantity;
    }
    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }
    public java.math.BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(java.math.BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
    public java.math.BigDecimal getTaxPercent() {
        return taxPercent;
    }

    public void setTaxPercent(java.math.BigDecimal taxPercent) {
        this.taxPercent = taxPercent;
    }
    public java.math.BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(java.math.BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
    public java.math.BigDecimal getReceivedQuantity() {
        return receivedQuantity;
    }

    public void setReceivedQuantity(java.math.BigDecimal receivedQuantity) {
        this.receivedQuantity = receivedQuantity;
    }
}

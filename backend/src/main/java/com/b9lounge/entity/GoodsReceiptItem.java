package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "goods_receipt_items")
public class GoodsReceiptItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "goods_receipt_id")
    private Long goodsReceiptId;
    @Column(name = "purchase_order_item_id")
    private Long purchaseOrderItemId;
    @Column(name = "inventory_item_id")
    private Long inventoryItemId;
    @Column(name = "quantity_received")
    private java.math.BigDecimal quantityReceived;
    @Column(name = "unit_cost")
    private java.math.BigDecimal unitCost = new java.math.BigDecimal("0.00");
    @Column(name = "expiry_date")
    private java.time.LocalDate expiryDate;
    @Column(name = "batch_number")
    private String batchNumber;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getGoodsReceiptId() {
        return goodsReceiptId;
    }

    public void setGoodsReceiptId(Long goodsReceiptId) {
        this.goodsReceiptId = goodsReceiptId;
    }
    public Long getPurchaseOrderItemId() {
        return purchaseOrderItemId;
    }

    public void setPurchaseOrderItemId(Long purchaseOrderItemId) {
        this.purchaseOrderItemId = purchaseOrderItemId;
    }
    public Long getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(Long inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }
    public java.math.BigDecimal getQuantityReceived() {
        return quantityReceived;
    }

    public void setQuantityReceived(java.math.BigDecimal quantityReceived) {
        this.quantityReceived = quantityReceived;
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
    public String getBatchNumber() {
        return batchNumber;
    }

    public void setBatchNumber(String batchNumber) {
        this.batchNumber = batchNumber;
    }
}

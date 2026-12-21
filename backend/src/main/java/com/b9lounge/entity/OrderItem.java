package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "order_id")
    private Long orderId;
    @Column(name = "menu_item_id")
    private Long menuItemId;
    @Column(name = "variant_id")
    private Long variantId;
    @Column(name = "item_name")
    private String itemName;
    @Column(name = "variant_name")
    private String variantName;
    @Column(name = "quantity")
    private Integer quantity = 1;
    @Column(name = "unit_price")
    private java.math.BigDecimal unitPrice;
    @Column(name = "addons_total")
    private java.math.BigDecimal addonsTotal = new java.math.BigDecimal("0.00");
    @Column(name = "line_subtotal")
    private java.math.BigDecimal lineSubtotal;
    @Column(name = "discount_amount")
    private java.math.BigDecimal discountAmount = new java.math.BigDecimal("0.00");
    @Column(name = "tax_category_code")
    private String taxCategoryCode;
    @Column(name = "tax_rate_percent")
    private java.math.BigDecimal taxRatePercent = new java.math.BigDecimal("0.00");
    @Column(name = "tax_amount")
    private java.math.BigDecimal taxAmount = new java.math.BigDecimal("0.00");
    @Column(name = "line_total")
    private java.math.BigDecimal lineTotal;
    @Column(name = "prep_station")
    private String prepStation = "KITCHEN";
    @Column(name = "is_alcoholic")
    private Boolean isAlcoholic = false;
    @Column(name = "special_instructions")
    private String specialInstructions;
    @Column(name = "status")
    private String status = "NEW";
    @Column(name = "is_complimentary")
    private Boolean isComplimentary = false;
    @Column(name = "cancel_reason")
    private String cancelReason;
    @Column(name = "cancelled_by")
    private Long cancelledBy;
    @Column(name = "round_number")
    private Integer roundNumber = 1;
    @Column(name = "prepared_at")
    private java.time.LocalDateTime preparedAt;
    @Column(name = "served_at")
    private java.time.LocalDateTime servedAt;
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
    public Long getMenuItemId() {
        return menuItemId;
    }

    public void setMenuItemId(Long menuItemId) {
        this.menuItemId = menuItemId;
    }
    public Long getVariantId() {
        return variantId;
    }

    public void setVariantId(Long variantId) {
        this.variantId = variantId;
    }
    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }
    public String getVariantName() {
        return variantName;
    }

    public void setVariantName(String variantName) {
        this.variantName = variantName;
    }
    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
    public java.math.BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(java.math.BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
    public java.math.BigDecimal getAddonsTotal() {
        return addonsTotal;
    }

    public void setAddonsTotal(java.math.BigDecimal addonsTotal) {
        this.addonsTotal = addonsTotal;
    }
    public java.math.BigDecimal getLineSubtotal() {
        return lineSubtotal;
    }

    public void setLineSubtotal(java.math.BigDecimal lineSubtotal) {
        this.lineSubtotal = lineSubtotal;
    }
    public java.math.BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(java.math.BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }
    public String getTaxCategoryCode() {
        return taxCategoryCode;
    }

    public void setTaxCategoryCode(String taxCategoryCode) {
        this.taxCategoryCode = taxCategoryCode;
    }
    public java.math.BigDecimal getTaxRatePercent() {
        return taxRatePercent;
    }

    public void setTaxRatePercent(java.math.BigDecimal taxRatePercent) {
        this.taxRatePercent = taxRatePercent;
    }
    public java.math.BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(java.math.BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }
    public java.math.BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(java.math.BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
    public String getPrepStation() {
        return prepStation;
    }

    public void setPrepStation(String prepStation) {
        this.prepStation = prepStation;
    }
    public Boolean getIsAlcoholic() {
        return isAlcoholic;
    }

    public void setIsAlcoholic(Boolean isAlcoholic) {
        this.isAlcoholic = isAlcoholic;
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
    public Boolean getIsComplimentary() {
        return isComplimentary;
    }

    public void setIsComplimentary(Boolean isComplimentary) {
        this.isComplimentary = isComplimentary;
    }
    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }
    public Long getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(Long cancelledBy) {
        this.cancelledBy = cancelledBy;
    }
    public Integer getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(Integer roundNumber) {
        this.roundNumber = roundNumber;
    }
    public java.time.LocalDateTime getPreparedAt() {
        return preparedAt;
    }

    public void setPreparedAt(java.time.LocalDateTime preparedAt) {
        this.preparedAt = preparedAt;
    }
    public java.time.LocalDateTime getServedAt() {
        return servedAt;
    }

    public void setServedAt(java.time.LocalDateTime servedAt) {
        this.servedAt = servedAt;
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

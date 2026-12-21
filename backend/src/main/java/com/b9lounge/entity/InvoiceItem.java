package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "invoice_items")
public class InvoiceItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "invoice_id")
    private Long invoiceId;
    @Column(name = "order_item_id")
    private Long orderItemId;
    @Column(name = "item_name")
    private String itemName;
    @Column(name = "variant_name")
    private String variantName;
    @Column(name = "quantity")
    private Integer quantity = 1;
    @Column(name = "unit_price")
    private java.math.BigDecimal unitPrice;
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

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public Long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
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
}

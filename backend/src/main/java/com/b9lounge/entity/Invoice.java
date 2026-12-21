package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "invoice_number")
    private String invoiceNumber;
    @Column(name = "order_id")
    private Long orderId;
    @Column(name = "invoice_type")
    private String invoiceType = "TAX_INVOICE";
    @Column(name = "split_type")
    private String splitType = "NONE";
    @Column(name = "split_label")
    private String splitLabel;
    @Column(name = "customer_id")
    private Long customerId;
    @Column(name = "customer_name")
    private String customerName;
    @Column(name = "customer_gstin")
    private String customerGstin;
    @Column(name = "subtotal")
    private java.math.BigDecimal subtotal = new java.math.BigDecimal("0.00");
    @Column(name = "discount_total")
    private java.math.BigDecimal discountTotal = new java.math.BigDecimal("0.00");
    @Column(name = "taxable_amount")
    private java.math.BigDecimal taxableAmount = new java.math.BigDecimal("0.00");
    @Column(name = "cgst_total")
    private java.math.BigDecimal cgstTotal = new java.math.BigDecimal("0.00");
    @Column(name = "sgst_total")
    private java.math.BigDecimal sgstTotal = new java.math.BigDecimal("0.00");
    @Column(name = "service_charge")
    private java.math.BigDecimal serviceCharge = new java.math.BigDecimal("0.00");
    @Column(name = "round_off")
    private java.math.BigDecimal roundOff = new java.math.BigDecimal("0.00");
    @Column(name = "total_amount")
    private java.math.BigDecimal totalAmount = new java.math.BigDecimal("0.00");
    @Column(name = "paid_amount")
    private java.math.BigDecimal paidAmount = new java.math.BigDecimal("0.00");
    @Column(name = "balance_due")
    private java.math.BigDecimal balanceDue = new java.math.BigDecimal("0.00");
    @Column(name = "status")
    private String status = "DRAFT";
    @Column(name = "notes")
    private String notes;
    @Column(name = "generated_by")
    private Long generatedBy;
    @Column(name = "finalized_at")
    private java.time.LocalDateTime finalizedAt;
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
    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }
    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }
    public String getInvoiceType() {
        return invoiceType;
    }

    public void setInvoiceType(String invoiceType) {
        this.invoiceType = invoiceType;
    }
    public String getSplitType() {
        return splitType;
    }

    public void setSplitType(String splitType) {
        this.splitType = splitType;
    }
    public String getSplitLabel() {
        return splitLabel;
    }

    public void setSplitLabel(String splitLabel) {
        this.splitLabel = splitLabel;
    }
    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }
    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }
    public String getCustomerGstin() {
        return customerGstin;
    }

    public void setCustomerGstin(String customerGstin) {
        this.customerGstin = customerGstin;
    }
    public java.math.BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(java.math.BigDecimal subtotal) {
        this.subtotal = subtotal;
    }
    public java.math.BigDecimal getDiscountTotal() {
        return discountTotal;
    }

    public void setDiscountTotal(java.math.BigDecimal discountTotal) {
        this.discountTotal = discountTotal;
    }
    public java.math.BigDecimal getTaxableAmount() {
        return taxableAmount;
    }

    public void setTaxableAmount(java.math.BigDecimal taxableAmount) {
        this.taxableAmount = taxableAmount;
    }
    public java.math.BigDecimal getCgstTotal() {
        return cgstTotal;
    }

    public void setCgstTotal(java.math.BigDecimal cgstTotal) {
        this.cgstTotal = cgstTotal;
    }
    public java.math.BigDecimal getSgstTotal() {
        return sgstTotal;
    }

    public void setSgstTotal(java.math.BigDecimal sgstTotal) {
        this.sgstTotal = sgstTotal;
    }
    public java.math.BigDecimal getServiceCharge() {
        return serviceCharge;
    }

    public void setServiceCharge(java.math.BigDecimal serviceCharge) {
        this.serviceCharge = serviceCharge;
    }
    public java.math.BigDecimal getRoundOff() {
        return roundOff;
    }

    public void setRoundOff(java.math.BigDecimal roundOff) {
        this.roundOff = roundOff;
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
    public java.math.BigDecimal getBalanceDue() {
        return balanceDue;
    }

    public void setBalanceDue(java.math.BigDecimal balanceDue) {
        this.balanceDue = balanceDue;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public Long getGeneratedBy() {
        return generatedBy;
    }

    public void setGeneratedBy(Long generatedBy) {
        this.generatedBy = generatedBy;
    }
    public java.time.LocalDateTime getFinalizedAt() {
        return finalizedAt;
    }

    public void setFinalizedAt(java.time.LocalDateTime finalizedAt) {
        this.finalizedAt = finalizedAt;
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

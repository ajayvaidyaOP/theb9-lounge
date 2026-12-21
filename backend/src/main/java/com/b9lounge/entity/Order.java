package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "order_number")
    private String orderNumber;
    @Column(name = "order_type")
    private String orderType = "WAITER_ASSISTED";
    @Column(name = "table_id")
    private Long tableId;
    @Column(name = "table_session_id")
    private Long tableSessionId;
    @Column(name = "customer_id")
    private Long customerId;
    @Column(name = "guest_count")
    private Integer guestCount = 1;
    @Column(name = "waiter_id")
    private Long waiterId;
    @Column(name = "status")
    private String status = "NEW";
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
    @Column(name = "payment_status")
    private String paymentStatus = "UNPAID";
    @Column(name = "special_instructions")
    private String specialInstructions;
    @Column(name = "kitchen_status")
    private String kitchenStatus = "NEW";
    @Column(name = "bar_status")
    private String barStatus = "NEW";
    @Column(name = "client_request_id")
    private String clientRequestId;
    @Column(name = "is_complimentary")
    private Boolean isComplimentary = false;
    @Column(name = "cancellation_reason")
    private String cancellationReason;
    @Column(name = "cancelled_by")
    private Long cancelledBy;
    @Column(name = "placed_at")
    private java.time.LocalDateTime placedAt;
    @Column(name = "completed_at")
    private java.time.LocalDateTime completedAt;
    @Column(name = "created_by")
    private Long createdBy;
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
    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }
    public String getOrderType() {
        return orderType;
    }

    public void setOrderType(String orderType) {
        this.orderType = orderType;
    }
    public Long getTableId() {
        return tableId;
    }

    public void setTableId(Long tableId) {
        this.tableId = tableId;
    }
    public Long getTableSessionId() {
        return tableSessionId;
    }

    public void setTableSessionId(Long tableSessionId) {
        this.tableSessionId = tableSessionId;
    }
    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }
    public Integer getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(Integer guestCount) {
        this.guestCount = guestCount;
    }
    public Long getWaiterId() {
        return waiterId;
    }

    public void setWaiterId(Long waiterId) {
        this.waiterId = waiterId;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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
    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
    public String getSpecialInstructions() {
        return specialInstructions;
    }

    public void setSpecialInstructions(String specialInstructions) {
        this.specialInstructions = specialInstructions;
    }
    public String getKitchenStatus() {
        return kitchenStatus;
    }

    public void setKitchenStatus(String kitchenStatus) {
        this.kitchenStatus = kitchenStatus;
    }
    public String getBarStatus() {
        return barStatus;
    }

    public void setBarStatus(String barStatus) {
        this.barStatus = barStatus;
    }
    public String getClientRequestId() {
        return clientRequestId;
    }

    public void setClientRequestId(String clientRequestId) {
        this.clientRequestId = clientRequestId;
    }
    public Boolean getIsComplimentary() {
        return isComplimentary;
    }

    public void setIsComplimentary(Boolean isComplimentary) {
        this.isComplimentary = isComplimentary;
    }
    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }
    public Long getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(Long cancelledBy) {
        this.cancelledBy = cancelledBy;
    }
    public java.time.LocalDateTime getPlacedAt() {
        return placedAt;
    }

    public void setPlacedAt(java.time.LocalDateTime placedAt) {
        this.placedAt = placedAt;
    }
    public java.time.LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(java.time.LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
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

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cash_registers")
public class CashRegister {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "register_code")
    private String registerCode;
    @Column(name = "register_date")
    private java.time.LocalDate registerDate;
    @Column(name = "shift_id")
    private Long shiftId;
    @Column(name = "opened_by")
    private Long openedBy;
    @Column(name = "closed_by")
    private Long closedBy;
    @Column(name = "opening_balance")
    private java.math.BigDecimal openingBalance = new java.math.BigDecimal("0.00");
    @Column(name = "cash_sales")
    private java.math.BigDecimal cashSales = new java.math.BigDecimal("0.00");
    @Column(name = "cash_refunds")
    private java.math.BigDecimal cashRefunds = new java.math.BigDecimal("0.00");
    @Column(name = "cash_additions")
    private java.math.BigDecimal cashAdditions = new java.math.BigDecimal("0.00");
    @Column(name = "cash_withdrawals")
    private java.math.BigDecimal cashWithdrawals = new java.math.BigDecimal("0.00");
    @Column(name = "cash_expenses")
    private java.math.BigDecimal cashExpenses = new java.math.BigDecimal("0.00");
    @Column(name = "expected_closing")
    private java.math.BigDecimal expectedClosing = new java.math.BigDecimal("0.00");
    @Column(name = "actual_closing")
    private java.math.BigDecimal actualClosing;
    @Column(name = "difference")
    private java.math.BigDecimal difference;
    @Column(name = "status")
    private String status = "OPEN";
    @Column(name = "approval_status")
    private String approvalStatus = "PENDING";
    @Column(name = "approved_by")
    private Long approvedBy;
    @Column(name = "approved_at")
    private java.time.LocalDateTime approvedAt;
    @Column(name = "notes")
    private String notes;
    @Column(name = "opened_at")
    private java.time.LocalDateTime openedAt;
    @Column(name = "closed_at")
    private java.time.LocalDateTime closedAt;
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
    public String getRegisterCode() {
        return registerCode;
    }

    public void setRegisterCode(String registerCode) {
        this.registerCode = registerCode;
    }
    public java.time.LocalDate getRegisterDate() {
        return registerDate;
    }

    public void setRegisterDate(java.time.LocalDate registerDate) {
        this.registerDate = registerDate;
    }
    public Long getShiftId() {
        return shiftId;
    }

    public void setShiftId(Long shiftId) {
        this.shiftId = shiftId;
    }
    public Long getOpenedBy() {
        return openedBy;
    }

    public void setOpenedBy(Long openedBy) {
        this.openedBy = openedBy;
    }
    public Long getClosedBy() {
        return closedBy;
    }

    public void setClosedBy(Long closedBy) {
        this.closedBy = closedBy;
    }
    public java.math.BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public void setOpeningBalance(java.math.BigDecimal openingBalance) {
        this.openingBalance = openingBalance;
    }
    public java.math.BigDecimal getCashSales() {
        return cashSales;
    }

    public void setCashSales(java.math.BigDecimal cashSales) {
        this.cashSales = cashSales;
    }
    public java.math.BigDecimal getCashRefunds() {
        return cashRefunds;
    }

    public void setCashRefunds(java.math.BigDecimal cashRefunds) {
        this.cashRefunds = cashRefunds;
    }
    public java.math.BigDecimal getCashAdditions() {
        return cashAdditions;
    }

    public void setCashAdditions(java.math.BigDecimal cashAdditions) {
        this.cashAdditions = cashAdditions;
    }
    public java.math.BigDecimal getCashWithdrawals() {
        return cashWithdrawals;
    }

    public void setCashWithdrawals(java.math.BigDecimal cashWithdrawals) {
        this.cashWithdrawals = cashWithdrawals;
    }
    public java.math.BigDecimal getCashExpenses() {
        return cashExpenses;
    }

    public void setCashExpenses(java.math.BigDecimal cashExpenses) {
        this.cashExpenses = cashExpenses;
    }
    public java.math.BigDecimal getExpectedClosing() {
        return expectedClosing;
    }

    public void setExpectedClosing(java.math.BigDecimal expectedClosing) {
        this.expectedClosing = expectedClosing;
    }
    public java.math.BigDecimal getActualClosing() {
        return actualClosing;
    }

    public void setActualClosing(java.math.BigDecimal actualClosing) {
        this.actualClosing = actualClosing;
    }
    public java.math.BigDecimal getDifference() {
        return difference;
    }

    public void setDifference(java.math.BigDecimal difference) {
        this.difference = difference;
    }
    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    public String getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus) {
        this.approvalStatus = approvalStatus;
    }
    public Long getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy) {
        this.approvedBy = approvedBy;
    }
    public java.time.LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(java.time.LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public java.time.LocalDateTime getOpenedAt() {
        return openedAt;
    }

    public void setOpenedAt(java.time.LocalDateTime openedAt) {
        this.openedAt = openedAt;
    }
    public java.time.LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(java.time.LocalDateTime closedAt) {
        this.closedAt = closedAt;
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

package com.b9lounge.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customers")
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "customer_code")
    private String customerCode;
    @Column(name = "full_name")
    private String fullName;
    @Column(name = "mobile")
    private String mobile;
    @Column(name = "email")
    private String email;
    @Column(name = "date_of_birth")
    private java.time.LocalDate dateOfBirth;
    @Column(name = "anniversary_date")
    private java.time.LocalDate anniversaryDate;
    @Column(name = "gender")
    private String gender;
    @Column(name = "segment")
    private String segment = "NEW";
    @Column(name = "is_vip")
    private Boolean isVip = false;
    @Column(name = "marketing_consent")
    private Boolean marketingConsent = false;
    @Column(name = "consent_whatsapp")
    private Boolean consentWhatsapp = false;
    @Column(name = "consent_email")
    private Boolean consentEmail = false;
    @Column(name = "consent_sms")
    private Boolean consentSms = false;
    @Column(name = "total_visits")
    private Integer totalVisits = 0;
    @Column(name = "total_spend")
    private java.math.BigDecimal totalSpend = new java.math.BigDecimal("0.00");
    @Column(name = "last_visit_at")
    private java.time.LocalDateTime lastVisitAt;
    @Column(name = "notes")
    private String notes;
    @Column(name = "is_demo")
    private Boolean isDemo = false;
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
    public String getCustomerCode() {
        return customerCode;
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }
    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }
    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
    public java.time.LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(java.time.LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }
    public java.time.LocalDate getAnniversaryDate() {
        return anniversaryDate;
    }

    public void setAnniversaryDate(java.time.LocalDate anniversaryDate) {
        this.anniversaryDate = anniversaryDate;
    }
    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }
    public String getSegment() {
        return segment;
    }

    public void setSegment(String segment) {
        this.segment = segment;
    }
    public Boolean getIsVip() {
        return isVip;
    }

    public void setIsVip(Boolean isVip) {
        this.isVip = isVip;
    }
    public Boolean getMarketingConsent() {
        return marketingConsent;
    }

    public void setMarketingConsent(Boolean marketingConsent) {
        this.marketingConsent = marketingConsent;
    }
    public Boolean getConsentWhatsapp() {
        return consentWhatsapp;
    }

    public void setConsentWhatsapp(Boolean consentWhatsapp) {
        this.consentWhatsapp = consentWhatsapp;
    }
    public Boolean getConsentEmail() {
        return consentEmail;
    }

    public void setConsentEmail(Boolean consentEmail) {
        this.consentEmail = consentEmail;
    }
    public Boolean getConsentSms() {
        return consentSms;
    }

    public void setConsentSms(Boolean consentSms) {
        this.consentSms = consentSms;
    }
    public Integer getTotalVisits() {
        return totalVisits;
    }

    public void setTotalVisits(Integer totalVisits) {
        this.totalVisits = totalVisits;
    }
    public java.math.BigDecimal getTotalSpend() {
        return totalSpend;
    }

    public void setTotalSpend(java.math.BigDecimal totalSpend) {
        this.totalSpend = totalSpend;
    }
    public java.time.LocalDateTime getLastVisitAt() {
        return lastVisitAt;
    }

    public void setLastVisitAt(java.time.LocalDateTime lastVisitAt) {
        this.lastVisitAt = lastVisitAt;
    }
    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
    public Boolean getIsDemo() {
        return isDemo;
    }

    public void setIsDemo(Boolean isDemo) {
        this.isDemo = isDemo;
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

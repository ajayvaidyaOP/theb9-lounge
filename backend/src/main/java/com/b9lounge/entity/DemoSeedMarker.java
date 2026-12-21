package com.b9lounge.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "demo_seed_markers")
public class DemoSeedMarker {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "seed_key")
    private String seedKey;
    @Column(name = "description")
    private String description;
    @Column(name = "record_count")
    private Integer recordCount = 0;
    @Column(name = "applied_at")
    private java.time.LocalDateTime appliedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
    public String getSeedKey() {
        return seedKey;
    }

    public void setSeedKey(String seedKey) {
        this.seedKey = seedKey;
    }
    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
    public Integer getRecordCount() {
        return recordCount;
    }

    public void setRecordCount(Integer recordCount) {
        this.recordCount = recordCount;
    }
    public java.time.LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(java.time.LocalDateTime appliedAt) {
        this.appliedAt = appliedAt;
    }

    @PrePersist
    void onCreate() {
    }
}

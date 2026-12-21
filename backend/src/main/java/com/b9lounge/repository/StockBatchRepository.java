package com.b9lounge.repository;

import com.b9lounge.entity.StockBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {
    List<StockBatch> findByInventoryItemIdOrderByExpiryDateAsc(Long inventoryItemId);
    List<StockBatch> findByInventoryItemIdAndQuantityRemainingGreaterThanOrderByExpiryDateAsc(Long inventoryItemId, java.math.BigDecimal qty);
    List<StockBatch> findByExpiryDateBetween(LocalDate from, LocalDate to);
    List<StockBatch> findByExpiryDateBefore(LocalDate date);
}

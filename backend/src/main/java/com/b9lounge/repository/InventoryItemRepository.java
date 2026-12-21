package com.b9lounge.repository;

import com.b9lounge.entity.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long>, JpaSpecificationExecutor<InventoryItem> {
    Optional<InventoryItem> findBySku(String sku);
    boolean existsBySku(String sku);
    List<InventoryItem> findByIsActiveTrueOrderByNameAsc();
    List<InventoryItem> findByCategory(String category);
    List<InventoryItem> findByStorageArea(String storageArea);
    List<InventoryItem> findByIdIn(Collection<Long> ids);
    long countByIsActiveTrue();

    @Query("select i from InventoryItem i where i.isActive = true and i.currentStock <= i.reorderLevel")
    List<InventoryItem> findLowStock();

    @Query("select coalesce(sum(i.currentStock * i.unitCost), 0) from InventoryItem i where i.isActive = true")
    BigDecimal sumStockValuation();

    @Query("select coalesce(sum(i.currentStock * i.unitCost), 0) from InventoryItem i where i.isActive = true and i.storageArea = :area")
    BigDecimal sumStockValuationByArea(@Param("area") String area);
}

package com.b9lounge.repository;

import com.b9lounge.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    Page<StockMovement> findByInventoryItemIdOrderByCreatedAtDesc(Long inventoryItemId, Pageable pageable);
    Page<StockMovement> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<StockMovement> findByMovementTypeAndCreatedAtBetween(String movementType, LocalDateTime from, LocalDateTime to);
    List<StockMovement> findByReferenceTypeAndReferenceId(String referenceType, Long referenceId);
}

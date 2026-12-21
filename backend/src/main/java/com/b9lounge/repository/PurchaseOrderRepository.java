package com.b9lounge.repository;

import com.b9lounge.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {
    Optional<PurchaseOrder> findByPoNumber(String poNumber);
    List<PurchaseOrder> findBySupplierIdOrderByOrderDateDesc(Long supplierId);
    List<PurchaseOrder> findByStatus(String status);
    List<PurchaseOrder> findByOrderDateBetween(LocalDate from, LocalDate to);

    @Query("select coalesce(sum(po.totalAmount - po.paidAmount), 0) from PurchaseOrder po where po.supplierId = :supplierId and po.status not in ('DRAFT','CANCELLED')")
    BigDecimal sumPendingForSupplier(@Param("supplierId") Long supplierId);
}

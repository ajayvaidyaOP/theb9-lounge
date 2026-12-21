package com.b9lounge.repository;

import com.b9lounge.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long>, JpaSpecificationExecutor<Invoice> {
    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);
    List<Invoice> findByOrderId(Long orderId);
    List<Invoice> findByCustomerId(Long customerId);
    Page<Invoice> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    List<Invoice> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
    List<Invoice> findByStatusInAndCreatedAtBetween(List<String> statuses, LocalDateTime from, LocalDateTime to);
    long countByStatus(String status);

    @Query("select coalesce(sum(i.totalAmount), 0) from Invoice i where i.status = 'PAID' and i.createdAt between :from and :to")
    BigDecimal sumPaidInvoiceTotals(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(i.balanceDue), 0) from Invoice i where i.status in ('FINALIZED','PARTIALLY_PAID')")
    BigDecimal sumOutstanding();

    @Query("select coalesce(max(i.id), 0) from Invoice i")
    long maxId();
}

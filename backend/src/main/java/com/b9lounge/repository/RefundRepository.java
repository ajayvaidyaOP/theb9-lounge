package com.b9lounge.repository;

import com.b9lounge.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPaymentId(Long paymentId);
    List<Refund> findByStatusOrderByCreatedAtDesc(String status);
    List<Refund> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.status = 'PROCESSED' and r.processedAt between :from and :to")
    BigDecimal sumProcessedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}

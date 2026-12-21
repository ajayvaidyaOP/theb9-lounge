package com.b9lounge.repository;

import com.b9lounge.entity.Payment;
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
public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {
    Optional<Payment> findByPaymentReference(String paymentReference);
    Optional<Payment> findByGatewayPaymentId(String gatewayPaymentId);
    List<Payment> findByInvoiceId(Long invoiceId);
    List<Payment> findByInvoiceIdAndStatus(Long invoiceId, String status);
    List<Payment> findByOrderId(Long orderId);
    List<Payment> findByPaidAtBetween(LocalDateTime from, LocalDateTime to);
    List<Payment> findByPaidAtBetweenAndStatus(LocalDateTime from, LocalDateTime to, String status);
    List<Payment> findByPaidAtBetweenAndPaymentMode(LocalDateTime from, LocalDateTime to, String mode);
    Page<Payment> findByStatusOrderByPaidAtDesc(String status, Pageable pageable);

    @Query("select coalesce(sum(p.amount - coalesce((select coalesce(sum(r.amount),0) from Refund r where r.paymentId = p.id and r.status = 'PROCESSED'), 0)), 0) " +
           "from Payment p where p.status = 'SUCCESS' and p.paymentMode = :mode and p.paidAt between :from and :to")
    BigDecimal sumNetByMode(@Param("mode") String mode, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = 'SUCCESS' and p.paidAt between :from and :to")
    BigDecimal sumSuccessfulPayments(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select p.paymentMode, coalesce(sum(p.amount), 0) from Payment p where p.status = 'SUCCESS' and p.paidAt between :from and :to group by p.paymentMode")
    List<Object[]> sumByModeBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select p from Payment p where p.status = 'PENDING'")
    List<Payment> findPendingVerification();

    List<Payment> findByReservationId(Long reservationId);
}

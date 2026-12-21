package com.b9lounge.repository;

import com.b9lounge.entity.Order;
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
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
    Optional<Order> findByOrderNumber(String orderNumber);
    Optional<Order> findByClientRequestId(String clientRequestId);
    List<Order> findByTableIdAndStatusIn(Long tableId, List<String> statuses);
    Optional<Order> findFirstByTableIdAndStatusInOrderByPlacedAtDesc(Long tableId, List<String> statuses);
    List<Order> findByTableSessionIdAndStatusIn(Long sessionId, List<String> statuses);
    List<Order> findByWaiterIdAndStatusIn(Long waiterId, List<String> statuses);
    List<Order> findByWaiterIdAndPlacedAtBetween(Long waiterId, LocalDateTime from, LocalDateTime to);
    List<Order> findByPlacedAtBetween(LocalDateTime from, LocalDateTime to);
    Page<Order> findByStatusOrderByPlacedAtDesc(String status, Pageable pageable);
    long countByPlacedAtBetween(LocalDateTime from, LocalDateTime to);
    long countByPlacedAtBetweenAndStatus(LocalDateTime from, LocalDateTime to, String status);
    List<Order> findByTableIdAndStatus(Long tableId, String status);
    List<Order> findByStatusAndPlacedAtBefore(String status, LocalDateTime before);
    List<Order> findByCustomerIdOrderByPlacedAtDesc(Long customerId);
    List<Order> findTop20ByCustomerIdOrderByPlacedAtDesc(Long customerId);
    long countByTableSessionIdAndStatusNot(Long sessionId, String status);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.placedAt between :from and :to and o.status <> 'CANCELLED' and o.paymentStatus = 'PAID'")
    BigDecimal sumPaidSales(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.placedAt between :from and :to and o.status <> 'CANCELLED'")
    BigDecimal sumGrossSales(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(o.discountTotal), 0) from Order o where o.placedAt between :from and :to and o.status <> 'CANCELLED'")
    BigDecimal sumDiscounts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(o.cgstTotal + o.sgstTotal), 0) from Order o where o.placedAt between :from and :to and o.status <> 'CANCELLED'")
    BigDecimal sumTaxes(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select count(o) from Order o where o.placedAt between :from and :to and o.status <> 'CANCELLED'")
    long countSalesOrders(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select o from Order o where o.paymentStatus in ('UNPAID','PARTIAL') and o.status <> 'CANCELLED'")
    List<Order> findWithPendingPayments();

    @Query("select distinct o.tableId from Order o where o.tableId is not null and o.status in ('NEW','ACCEPTED','PREPARING','PARTIALLY_READY','READY','SERVED','BILLING_REQUESTED')")
    List<Long> findOccupiedTableIds();
}

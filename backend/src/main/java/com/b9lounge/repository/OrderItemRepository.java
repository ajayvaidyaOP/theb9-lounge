package com.b9lounge.repository;

import com.b9lounge.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderIdOrderByIdAsc(Long orderId);
    List<OrderItem> findByOrderIdIn(Collection<Long> orderIds);
    List<OrderItem> findByOrderIdAndStatusNot(Long orderId, String status);
    List<OrderItem> findByPrepStationAndStatusIn(String station, Collection<String> statuses);
    List<OrderItem> findByPrepStationAndStatus(String station, String status);
    long countByOrderIdAndStatus(Long orderId, String status);

    @Query("select oi.prepStation, coalesce(sum(oi.lineTotal), 0) from OrderItem oi, Order o " +
           "where oi.orderId = o.id and o.placedAt between :from and :to and o.status <> 'CANCELLED' " +
           "and oi.status <> 'CANCELLED' and oi.isComplimentary = false group by oi.prepStation")
    List<Object[]> revenueByStation(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select oi.menuItemId, oi.itemName, sum(oi.quantity), sum(oi.lineTotal) from OrderItem oi, Order o " +
           "where oi.orderId = o.id and o.placedAt between :from and :to and o.status <> 'CANCELLED' " +
           "and oi.status <> 'CANCELLED' group by oi.menuItemId, oi.itemName order by sum(oi.quantity) desc")
    List<Object[]> bestSellers(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select coalesce(sum(oi.lineTotal), 0) from OrderItem oi where oi.orderId = :orderId and oi.status <> 'CANCELLED'")
    java.math.BigDecimal sumActiveItemsByOrder(@Param("orderId") Long orderId);
}

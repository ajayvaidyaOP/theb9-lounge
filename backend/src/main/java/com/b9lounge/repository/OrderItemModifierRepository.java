package com.b9lounge.repository;

import com.b9lounge.entity.OrderItemModifier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemModifierRepository extends JpaRepository<OrderItemModifier, Long> {
    List<OrderItemModifier> findByOrderItemId(Long orderItemId);
    List<OrderItemModifier> findByOrderItemIdIn(List<Long> orderItemIds);
}

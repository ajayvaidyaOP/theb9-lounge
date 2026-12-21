package com.b9lounge.repository;

import com.b9lounge.entity.KitchenTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KitchenTicketRepository extends JpaRepository<KitchenTicket, Long> {
    List<KitchenTicket> findByStatusInOrderByCreatedAtAsc(List<String> statuses);
    List<KitchenTicket> findByStationAndStatusInOrderByCreatedAtAsc(String station, List<String> statuses);
    List<KitchenTicket> findByOrderId(Long orderId);
    Optional<KitchenTicket> findByTicketNumber(String ticketNumber);
    List<KitchenTicket> findByStatus(String status);
    long countByStatusIn(List<String> statuses);
}

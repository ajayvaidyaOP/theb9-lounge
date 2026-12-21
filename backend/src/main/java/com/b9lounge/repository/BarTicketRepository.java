package com.b9lounge.repository;

import com.b9lounge.entity.BarTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BarTicketRepository extends JpaRepository<BarTicket, Long> {
    List<BarTicket> findByStatusInOrderByCreatedAtAsc(List<String> statuses);
    List<BarTicket> findByOrderId(Long orderId);
    Optional<BarTicket> findByTicketNumber(String ticketNumber);
    List<BarTicket> findByStatus(String status);
    long countByStatusIn(List<String> statuses);
}

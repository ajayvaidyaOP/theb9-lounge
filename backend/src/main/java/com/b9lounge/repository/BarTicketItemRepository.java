package com.b9lounge.repository;

import com.b9lounge.entity.BarTicketItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BarTicketItemRepository extends JpaRepository<BarTicketItem, Long> {
    List<BarTicketItem> findByTicketId(Long ticketId);
    List<BarTicketItem> findByTicketIdIn(List<Long> ticketIds);
}

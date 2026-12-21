package com.b9lounge.repository;

import com.b9lounge.entity.Campaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CampaignRepository extends JpaRepository<Campaign, Long> {
    List<Campaign> findAllByOrderByCreatedAtDesc();
    List<Campaign> findByStatus(String status);
    List<Campaign> findByStatusAndScheduledAtLessThanEqual(String status, LocalDateTime now);
}

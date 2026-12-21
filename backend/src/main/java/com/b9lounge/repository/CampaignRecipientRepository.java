package com.b9lounge.repository;

import com.b9lounge.entity.CampaignRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, Long> {
    List<CampaignRecipient> findByCampaignIdOrderByIdAsc(Long campaignId);
    long countByCampaignIdAndStatus(Long campaignId, String status);
    long countByCampaignId(Long campaignId);
    List<CampaignRecipient> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}

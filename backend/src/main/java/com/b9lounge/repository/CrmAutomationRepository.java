package com.b9lounge.repository;

import com.b9lounge.entity.CrmAutomation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CrmAutomationRepository extends JpaRepository<CrmAutomation, Long> {
    List<CrmAutomation> findAllByOrderByCreatedAtDesc();
    List<CrmAutomation> findByStatus(String status);
    List<CrmAutomation> findByTriggerTypeAndStatus(String triggerType, String status);
    List<CrmAutomation> findByStatusAndTriggerTypeOrderByIdAsc(String status, String triggerType);
}

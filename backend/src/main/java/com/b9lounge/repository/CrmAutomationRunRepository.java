package com.b9lounge.repository;

import com.b9lounge.entity.CrmAutomationRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CrmAutomationRunRepository extends JpaRepository<CrmAutomationRun, Long> {
    List<CrmAutomationRun> findByAutomationIdOrderByCreatedAtDesc(Long automationId);
    List<CrmAutomationRun> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<CrmAutomationRun> findAllByOrderByCreatedAtDesc();
    boolean existsByRunKey(String runKey);
    long countByAutomationId(Long automationId);
    long countByAutomationIdAndStatus(Long automationId, String status);
}

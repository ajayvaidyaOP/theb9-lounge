package com.b9lounge.repository;

import com.b9lounge.entity.CustomerFeedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CustomerFeedbackRepository extends JpaRepository<CustomerFeedback, Long>, JpaSpecificationExecutor<CustomerFeedback> {
    Page<CustomerFeedback> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    List<CustomerFeedback> findByOrderId(Long orderId);
    long countByStatus(String status);
    List<CustomerFeedback> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}

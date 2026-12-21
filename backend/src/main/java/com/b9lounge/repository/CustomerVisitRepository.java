package com.b9lounge.repository;

import com.b9lounge.entity.CustomerVisit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomerVisitRepository extends JpaRepository<CustomerVisit, Long> {
    List<CustomerVisit> findByCustomerIdOrderByVisitDateDesc(Long customerId);
    boolean existsByOrderId(Long orderId);
    long countByCustomerId(Long customerId);
}

package com.b9lounge.repository;

import com.b9lounge.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {
    Optional<Customer> findByMobile(String mobile);
    Optional<Customer> findByCustomerCode(String customerCode);
    boolean existsByMobile(String mobile);
    List<Customer> findBySegment(String segment);
    List<Customer> findByIsVipTrue();
    long countBySegment(String segment);
    List<Customer> findTop10ByOrderByTotalSpendDesc();
}

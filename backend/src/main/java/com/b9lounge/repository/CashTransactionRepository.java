package com.b9lounge.repository;

import com.b9lounge.entity.CashTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CashTransactionRepository extends JpaRepository<CashTransaction, Long> {
    List<CashTransaction> findByCashRegisterIdOrderByCreatedAtAsc(Long cashRegisterId);
    List<CashTransaction> findByPaymentId(Long paymentId);
}

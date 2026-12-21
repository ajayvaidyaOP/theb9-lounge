package com.b9lounge.repository;

import com.b9lounge.entity.CashRegister;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CashRegisterRepository extends JpaRepository<CashRegister, Long> {
    Optional<CashRegister> findByRegisterCode(String registerCode);
    List<CashRegister> findByRegisterDateOrderByOpenedAtDesc(LocalDate date);
    Optional<CashRegister> findFirstByStatusOrderByOpenedAtDesc(String status);
    List<CashRegister> findByStatus(String status);
    List<CashRegister> findByRegisterDateBetween(LocalDate from, LocalDate to);
}

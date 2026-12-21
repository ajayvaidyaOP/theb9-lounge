package com.b9lounge.repository;

import com.b9lounge.entity.ReservationDeposit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReservationDepositRepository extends JpaRepository<ReservationDeposit, Long> {
    List<ReservationDeposit> findByReservationId(Long reservationId);
}

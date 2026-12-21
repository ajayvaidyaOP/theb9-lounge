package com.b9lounge.repository;

import com.b9lounge.entity.Reservation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long>, JpaSpecificationExecutor<Reservation> {
    Optional<Reservation> findByReferenceNumber(String referenceNumber);
    List<Reservation> findByReservationDateOrderByStartTimeAsc(LocalDate date);
    List<Reservation> findByReservationDateBetweenOrderByStartTimeAsc(LocalDate from, LocalDate to);
    Page<Reservation> findByStatusOrderByStartTimeDesc(String status, Pageable pageable);
    List<Reservation> findByTableIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(
            Long tableId, LocalDateTime end, LocalDateTime start, List<String> statuses);
    List<Reservation> findByMobileOrderByStartTimeDesc(String mobile);
    List<Reservation> findByCustomerIdOrderByStartTimeDesc(Long customerId);
    List<Reservation> findByStatusAndReservationDate(String status, LocalDate date);
    long countByReservationDate(LocalDate date);
    long countByReservationDateAndStatus(LocalDate date, String status);
    long countByStatus(String status);

    @Query("select r from Reservation r where r.reservationDate = :date and r.status in ('CONFIRMED','PENDING') and r.tableId is null")
    List<Reservation> findUnassignedActiveForDate(@Param("date") LocalDate date);

    @Query("select count(r) from Reservation r where r.status = :status and r.reservationDate between :from and :to")
    long countByStatusAndDateRange(@Param("status") String status, @Param("from") LocalDate from, @Param("to") LocalDate to);
}

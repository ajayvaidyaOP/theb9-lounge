package com.b9lounge.repository;

import com.b9lounge.entity.QrVerificationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface QrVerificationLogRepository extends JpaRepository<QrVerificationLog, Long> {
    Page<QrVerificationLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<QrVerificationLog> findByResultOrderByCreatedAtDesc(String result, Pageable pageable);
    List<QrVerificationLog> findByTableIdAndCreatedAtAfter(Long tableId, LocalDateTime after);
    long countByResultAndCreatedAtAfter(String result, LocalDateTime after);
}

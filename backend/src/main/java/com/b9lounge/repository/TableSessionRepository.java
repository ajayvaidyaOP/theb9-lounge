package com.b9lounge.repository;

import com.b9lounge.entity.TableSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TableSessionRepository extends JpaRepository<TableSession, Long> {
    Optional<TableSession> findBySessionRef(String sessionRef);
    Optional<TableSession> findBySessionTokenHash(String sessionTokenHash);
    List<TableSession> findByTableIdAndStatus(Long tableId, String status);
    List<TableSession> findByTableIdAndStatusIn(Long tableId, List<String> statuses);
    Optional<TableSession> findFirstByTableIdAndStatusOrderByCreatedAtDesc(Long tableId, String status);
    List<TableSession> findByStatusAndExpiresAtBefore(String status, LocalDateTime now);
    long countByStatus(String status);
    List<TableSession> findByStatus(String status);
}

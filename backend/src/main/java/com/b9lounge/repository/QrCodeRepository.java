package com.b9lounge.repository;

import com.b9lounge.entity.QrCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QrCodeRepository extends JpaRepository<QrCode, Long> {
    Optional<QrCode> findByTokenId(String tokenId);
    List<QrCode> findByTableIdOrderByVersionDesc(Long tableId);
    Optional<QrCode> findFirstByTableIdOrderByVersionDesc(Long tableId);
    List<QrCode> findByTableIdAndStatus(Long tableId, String status);
    List<QrCode> findByStatus(String status);
    long countByStatus(String status);
}

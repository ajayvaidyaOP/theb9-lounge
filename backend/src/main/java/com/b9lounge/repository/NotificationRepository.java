package com.b9lounge.repository;

import com.b9lounge.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByTargetRoleOrderByCreatedAtDesc(String targetRole, Pageable pageable);
    List<Notification> findByTargetRoleAndIsReadFalseOrderByCreatedAtDesc(String targetRole);
    List<Notification> findByTargetUserIdAndIsReadFalseOrderByCreatedAtDesc(Long userId);
    List<Notification> findTop50ByOrderByCreatedAtDesc();
    long countByTargetRoleAndIsReadFalse(String targetRole);
    long countByIsReadFalse();

    @Query("select n from Notification n where (n.targetRole = :role or n.targetUserId = :userId) order by n.createdAt desc")
    List<Notification> findForUser(@Param("role") String role, @Param("userId") Long userId, Pageable pageable);

    @Query("select count(n) from Notification n where n.isRead = false and (n.targetRole = :role or n.targetUserId = :userId)")
    long countUnreadForUser(@Param("role") String role, @Param("userId") Long userId);
}

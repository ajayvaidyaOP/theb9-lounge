package com.b9lounge.repository;

import com.b9lounge.entity.StaffShiftAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffShiftAssignmentRepository extends JpaRepository<StaffShiftAssignment, Long> {
    List<StaffShiftAssignment> findByShiftId(Long shiftId);
    Optional<StaffShiftAssignment> findByShiftIdAndUserId(Long shiftId, Long userId);
    List<StaffShiftAssignment> findByUserIdOrderByCreatedAtDesc(Long userId);
}

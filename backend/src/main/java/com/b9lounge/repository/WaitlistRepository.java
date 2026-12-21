package com.b9lounge.repository;

import com.b9lounge.entity.Waitlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WaitlistRepository extends JpaRepository<Waitlist, Long> {
    List<Waitlist> findByStatusOrderByQueuedAtAsc(String status);
    List<Waitlist> findByMobileOrderByQueuedAtDesc(String mobile);
}

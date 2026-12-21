package com.b9lounge.repository;

import com.b9lounge.entity.DemoSeedMarker;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DemoSeedMarkerRepository extends JpaRepository<DemoSeedMarker, Long> {
    Optional<DemoSeedMarker> findBySeedKey(String seedKey);
}

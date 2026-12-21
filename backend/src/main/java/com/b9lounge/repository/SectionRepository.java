package com.b9lounge.repository;

import com.b9lounge.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SectionRepository extends JpaRepository<Section, Long> {
    List<Section> findByFloorIdOrderByDisplayOrderAsc(Long floorId);
    List<Section> findByFloorIdAndIsActiveTrueOrderByDisplayOrderAsc(Long floorId);
    List<Section> findByIsActiveTrueOrderByDisplayOrderAsc();
    Optional<Section> findByFloorIdAndNameIgnoreCase(Long floorId, String name);
    boolean existsByFloorIdAndNameIgnoreCase(Long floorId, String name);
}

package com.b9lounge.repository;

import com.b9lounge.entity.Floor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FloorRepository extends JpaRepository<Floor, Long> {
    List<Floor> findByIsActiveTrueOrderByDisplayOrderAsc();
    List<Floor> findAllByOrderByDisplayOrderAsc();
    Optional<Floor> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);
}

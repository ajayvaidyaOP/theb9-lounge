package com.b9lounge.repository;

import com.b9lounge.entity.RestaurantTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RestaurantTableRepository extends JpaRepository<RestaurantTable, Long> {
    Optional<RestaurantTable> findByTableNumberIgnoreCase(String tableNumber);
    boolean existsByTableNumberIgnoreCase(String tableNumber);
    List<RestaurantTable> findByFloorIdAndIsActiveTrueOrderByTableNumberAsc(Long floorId);
    List<RestaurantTable> findBySectionIdAndIsActiveTrueOrderByTableNumberAsc(Long sectionId);
    List<RestaurantTable> findByIsActiveTrueOrderByTableNumberAsc();
    List<RestaurantTable> findByAssignedWaiterIdAndIsActiveTrue(Long waiterId);
    long countByStatusAndIsActiveTrue(String status);
    long countByIsActiveTrue();

    @Query("select t from RestaurantTable t where t.isActive = true and t.mergedIntoTableId is null")
    List<RestaurantTable> findPrimaryActiveTables();

    @Query("select t from RestaurantTable t where t.mergedIntoTableId = :primaryId")
    List<RestaurantTable> findMergedChildren(@Param("primaryId") Long primaryId);

    @Query("select coalesce(sum(t.capacity), 0) from RestaurantTable t where t.isActive = true and t.mergedIntoTableId is null")
    long sumActiveCapacity();
}

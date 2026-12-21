package com.b9lounge.repository;

import com.b9lounge.entity.MenuItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MenuItemRepository extends JpaRepository<MenuItem, Long>, JpaSpecificationExecutor<MenuItem> {
    List<MenuItem> findByCategoryIdOrderBySortOrderAscNameAsc(Long categoryId);
    List<MenuItem> findByCategoryIdAndIsAvailableTrueOrderBySortOrderAsc(Long categoryId);
    List<MenuItem> findByIsAvailableTrueOrderByCategoryIdAscSortOrderAsc();
    List<MenuItem> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndCategoryId(String name, Long categoryId);
    List<MenuItem> findByIsBestsellerTrueAndIsAvailableTrue();
    List<MenuItem> findByIsRecommendedTrueAndIsAvailableTrue();
    long countByIsAlcoholicTrue();

    @Query("select m from MenuItem m where m.isAvailable = true and (lower(m.name) like lower(concat('%', :q, '%')) or lower(coalesce(m.description,'')) like lower(concat('%', :q, '%')))")
    List<MenuItem> searchAvailable(@Param("q") String query);
}

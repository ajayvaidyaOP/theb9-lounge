package com.b9lounge.repository;

import com.b9lounge.entity.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecipeRepository extends JpaRepository<Recipe, Long> {
    List<Recipe> findByMenuItemId(Long menuItemId);
    Optional<Recipe> findFirstByMenuItemIdAndMenuVariantId(Long menuItemId, Long variantId);
    Optional<Recipe> findFirstByMenuItemIdAndMenuVariantIdIsNullAndIsActiveTrue(Long menuItemId);
    List<Recipe> findByMenuItemIdIn(List<Long> menuItemIds);
    List<Recipe> findByIsActiveTrue();
}

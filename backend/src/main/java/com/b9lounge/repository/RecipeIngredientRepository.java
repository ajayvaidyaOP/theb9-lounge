package com.b9lounge.repository;

import com.b9lounge.entity.RecipeIngredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecipeIngredientRepository extends JpaRepository<RecipeIngredient, Long> {
    List<RecipeIngredient> findByRecipeId(Long recipeId);
    List<RecipeIngredient> findByRecipeIdIn(List<Long> recipeIds);
    void deleteByRecipeId(Long recipeId);
}

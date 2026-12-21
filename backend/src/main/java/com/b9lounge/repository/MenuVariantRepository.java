package com.b9lounge.repository;

import com.b9lounge.entity.MenuVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MenuVariantRepository extends JpaRepository<MenuVariant, Long> {
    List<MenuVariant> findByMenuItemIdAndIsActiveTrue(Long menuItemId);
    List<MenuVariant> findByMenuItemId(Long menuItemId);
}

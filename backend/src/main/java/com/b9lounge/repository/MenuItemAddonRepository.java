package com.b9lounge.repository;

import com.b9lounge.entity.MenuItemAddon;
import com.b9lounge.entity.MenuItemAddonId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MenuItemAddonRepository extends JpaRepository<MenuItemAddon, MenuItemAddonId> {
    List<MenuItemAddon> findByMenuItemId(Long menuItemId);
    void deleteByMenuItemId(Long menuItemId);
}

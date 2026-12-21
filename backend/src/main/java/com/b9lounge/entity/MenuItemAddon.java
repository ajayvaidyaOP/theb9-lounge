package com.b9lounge.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "menu_item_addons")
@IdClass(MenuItemAddonId.class)
public class MenuItemAddon {
    @Id
    @Column(name = "menu_item_id")
    private Long menuItemId;
    @Id
    @Column(name = "addon_id")
    private Long addonId;

    public Long getMenuItemId() {
        return menuItemId;
    }

    public void setMenuItemId(Long menuItemId) {
        this.menuItemId = menuItemId;
    }
    public Long getAddonId() {
        return addonId;
    }

    public void setAddonId(Long addonId) {
        this.addonId = addonId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MenuItemAddon that)) return false;
        return java.util.Objects.equals(menuItemId, that.menuItemId) && java.util.Objects.equals(addonId, that.addonId);
    }
    @Override
    public int hashCode() { return java.util.Objects.hash(menuItemId, addonId); }
}

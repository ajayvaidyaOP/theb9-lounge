package com.b9lounge.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite primary key for {@link MenuItemAddon}. */
public class MenuItemAddonId implements Serializable {

    private Long menuItemId;
    private Long addonId;

    public MenuItemAddonId() {
    }

    public MenuItemAddonId(Long menuItemId, Long addonId) {
        this.menuItemId = menuItemId;
        this.addonId = addonId;
    }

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
        if (!(o instanceof MenuItemAddonId that)) return false;
        return Objects.equals(menuItemId, that.menuItemId) && Objects.equals(addonId, that.addonId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(menuItemId, addonId);
    }
}

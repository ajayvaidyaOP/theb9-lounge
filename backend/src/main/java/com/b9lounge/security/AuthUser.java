package com.b9lounge.security;

import com.b9lounge.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Authenticated principal carrying the user, role code and permission codes.
 */
public class AuthUser implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final String fullName;
    private final String roleCode;
    private final boolean active;
    private final boolean locked;
    private final Set<String> permissions;

    public AuthUser(Long id, String username, String password, String fullName, String roleCode,
                    boolean active, boolean locked, Set<String> permissions) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.roleCode = roleCode;
        this.active = active;
        this.locked = locked;
        this.permissions = permissions == null ? new HashSet<>() : permissions;
    }

    public static AuthUser from(User user, Set<String> permissions) {
        String roleCode = user.getRole() != null ? user.getRole().getCode() : "UNKNOWN";
        return new AuthUser(user.getId(), user.getUsername(), user.getPasswordHash(), user.getFullName(),
                roleCode, Boolean.TRUE.equals(user.getIsActive()),
                Boolean.TRUE.equals(user.getIsAccountLocked()), permissions);
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public boolean hasPermission(String code) {
        return permissions.contains(code);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = new HashSet<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + roleCode));
        for (String p : permissions) {
            authorities.add(new SimpleGrantedAuthority("PERM_" + p));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}

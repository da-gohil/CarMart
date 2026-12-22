package com.carmart.auth;

import com.carmart.user.Role;
import com.carmart.user.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/** The authenticated principal, stored in the Redis session. Use {@code @AuthenticationPrincipal AppUserDetails me}. */
public record AppUserDetails(long id, String email, String fullName, Role role, String passwordHash, boolean enabled)
        implements UserDetails, Serializable {

    public static AppUserDetails of(User u) {
        return new AppUserDetails(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getPasswordHash(), u.isEnabled());
    }

    public boolean isStaff() { return role == Role.AGENT || role == Role.ADMIN; }
    public boolean isAdmin() { return role == Role.ADMIN; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_" + role.name())); }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isEnabled() { return enabled; }
}

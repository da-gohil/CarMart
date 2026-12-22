package com.carmart.admin;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.user.Role;
import com.carmart.user.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class AdminUserService {
    static final BigDecimal DEFAULT_COMMISSION = new BigDecimal("0.0200");

    private final AdminUserRepository users;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public AdminUserService(AdminUserRepository users, FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    public record UserRow(long id, String email, String fullName, String phone, String role, BigDecimal commissionRate,
                          boolean enabled, Instant createdAt) {
        static UserRow of(User u) {
            return new UserRow(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole().name(),
                    u.getCommissionRate(), u.isEnabled(), u.getCreatedAt());
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<UserRow> search(String q, Role role, int page, int size) {
        String pattern = "%" + (q == null ? "" : q.trim().toLowerCase()) + "%";
        return PageResponse.of(users.search(pattern, role, PageRequest.of(page, size, Sort.by("email"))), UserRow::of);
    }

    @Transactional
    public UserRow update(long id, Role role, BigDecimal commissionRate, boolean enabled, AppUserDetails me) {
        var u = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (id == me.id() && (role != u.getRole() || !enabled)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot change your own role or disable yourself");
        }
        boolean signOut = role != u.getRole() || (u.isEnabled() && !enabled);
        u.setRole(role);
        u.setEnabled(enabled);
        u.setCommissionRate(role != Role.AGENT ? null
                : commissionRate != null ? commissionRate
                : u.getCommissionRate() != null ? u.getCommissionRate() : DEFAULT_COMMISSION);
        if (signOut) {
            // The session caches the principal (role, enabled), so end it for the change to apply now.
            String email = u.getEmail();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { sessions.findByPrincipalName(email).keySet().forEach(sessions::deleteById); }
            });
        }
        return UserRow.of(u);
    }
}

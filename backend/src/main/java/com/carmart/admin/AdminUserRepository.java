package com.carmart.admin;

import com.carmart.user.Role;
import com.carmart.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AdminUserRepository extends JpaRepository<User, Long> {

    /** {@code pattern} is a lower-case LIKE pattern ("%" matches everyone); role is optional. */
    @Query("select u from User u where (:role is null or u.role = :role)"
            + " and (lower(u.email) like :pattern or lower(u.fullName) like :pattern)")
    Page<User> search(String pattern, Role role, Pageable pageable);
}

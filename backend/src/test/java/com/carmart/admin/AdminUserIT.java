package com.carmart.admin;

import com.carmart.IntegrationTest;
import com.carmart.user.Role;
import com.carmart.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
class AdminUserIT extends IntegrationTest {
    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void disablingAUserEndsTheirSession() {
        var admin = StaffBrowser.signedIn(http, users, encoder, Role.ADMIN);
        var customer = StaffBrowser.signedIn(http, users, encoder, Role.CUSTOMER);
        assertThat(customer.call(HttpMethod.GET, "/api/auth/me", null).getStatusCode()).isEqualTo(HttpStatus.OK);

        var res = admin.call(HttpMethod.PUT, "/api/admin/users/" + customer.user.getId(),
                Map.of("role", "CUSTOMER", "enabled", false));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).containsEntry("enabled", false);

        assertThat(customer.call(HttpMethod.GET, "/api/auth/me", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(admin.call(HttpMethod.GET, "/api/auth/me", null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void promotingToAgentSetsCommissionAndAdminsCannotDemoteThemselves() {
        var admin = StaffBrowser.signedIn(http, users, encoder, Role.ADMIN);
        var customer = StaffBrowser.signedIn(http, users, encoder, Role.CUSTOMER);

        var body = new HashMap<String, Object>(Map.of("role", "AGENT", "enabled", true));
        var promoted = admin.call(HttpMethod.PUT, "/api/admin/users/" + customer.user.getId(), body).getBody();
        assertThat(promoted).containsEntry("role", "AGENT").containsEntry("commissionRate", 0.02);
        body.put("commissionRate", 0.9);
        assertThat(admin.call(HttpMethod.PUT, "/api/admin/users/" + customer.user.getId(), body).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(admin.call(HttpMethod.PUT, "/api/admin/users/" + admin.user.getId(), Map.of("role", "AGENT", "enabled", true))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        var found = admin.call(HttpMethod.GET, "/api/admin/users?role=AGENT&q=" + customer.user.getEmail().substring(0, 12).toUpperCase(), null);
        assertThat((List<Map<String, Object>>) found.getBody().get("content"))
                .extracting(u -> u.get("email")).containsExactly(customer.user.getEmail());
        assertThat(customer.call(HttpMethod.GET, "/api/admin/users", null).getStatusCode()).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
    }
}

package com.carmart.auth;

import com.carmart.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AuthIT extends IntegrationTest {

    @Autowired TestRestTemplate http;

    /** Minimal browser: keeps the session + XSRF cookies and echoes the token header like Angular does. */
    class Browser {
        String session, xsrf;

        ResponseEntity<Map> call(HttpMethod method, String url, Object body) {
            if (xsrf == null) capture(http.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers(false)), Map.class));
            var res = http.exchange(url, method, new HttpEntity<>(body, headers(true)), Map.class);
            capture(res);
            return res;
        }

        HttpHeaders headers(boolean withToken) {
            var h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            var cookies = new StringBuilder();
            if (session != null) cookies.append("CARMART_SESSION=").append(session).append("; ");
            if (xsrf != null) cookies.append("XSRF-TOKEN=").append(xsrf);
            if (!cookies.isEmpty()) h.add(HttpHeaders.COOKIE, cookies.toString());
            if (withToken && xsrf != null) h.add("X-XSRF-TOKEN", xsrf);
            return h;
        }

        void capture(ResponseEntity<?> res) {
            List<String> set = res.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of());
            for (String c : set) {
                String kv = c.split(";", 2)[0];
                String name = kv.substring(0, kv.indexOf('=')), value = kv.substring(kv.indexOf('=') + 1);
                if (name.equals("CARMART_SESSION")) session = value.isEmpty() ? null : value;
                if (name.equals("XSRF-TOKEN") && !value.isEmpty()) xsrf = value;
            }
        }
    }

    @Test
    void registerThenMeThenLogout() {
        var b = new Browser();
        String email = "u" + UUID.randomUUID() + "@example.com";
        var reg = b.call(HttpMethod.POST, "/api/auth/register",
                Map.of("email", email, "password", "longenough1", "fullName", "<b>Pat</b> Doe"));
        assertThat(reg.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(reg.getBody()).containsEntry("role", "CUSTOMER").containsEntry("fullName", "Pat Doe");

        assertThat(b.call(HttpMethod.GET, "/api/auth/me", null).getBody()).containsEntry("email", email);
        assertThat(b.call(HttpMethod.POST, "/api/auth/logout", null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(b.call(HttpMethod.GET, "/api/auth/me", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        var login = b.call(HttpMethod.POST, "/api/auth/login", Map.of("email", email.toUpperCase(), "password", "longenough1"));
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        var dup = b.call(HttpMethod.POST, "/api/auth/register", Map.of("email", email, "password", "longenough1", "fullName", "X"));
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void postWithoutCsrfTokenIsRejected() {
        var h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        var res = http.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(Map.of("email", "a@b.co", "password", "x"), h), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void wrongPasswordIs401AndStaffRoutesNeedLogin() {
        var b = new Browser();
        assertThat(b.call(HttpMethod.POST, "/api/auth/login", Map.of("email", "nobody@example.com", "password", "nope12345"))
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(b.call(HttpMethod.GET, "/api/staff/inquiries", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}

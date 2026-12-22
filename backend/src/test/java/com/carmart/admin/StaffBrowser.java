package com.carmart.admin;

import com.carmart.user.Role;
import com.carmart.user.User;
import com.carmart.user.UserRepository;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Cookie + CSRF browser like AuthIT's, plus user creation and multipart, for the inventory/admin tests. */
public class StaffBrowser {
    public static final String PASSWORD = "longenough1";

    private final TestRestTemplate http;
    public final User user;
    String session, xsrf;
    /** Each browser gets its own client IP (honoured via forward-headers-strategy), so per-IP login limits don't trip across tests. */
    private final String ip = "10.%d.%d.%d".formatted(SEQ.nextInt(256), SEQ.nextInt(256), 1 + SEQ.nextInt(254));
    private static final java.util.Random SEQ = new java.util.Random();

    private StaffBrowser(TestRestTemplate http, User user) {
        this.http = http;
        this.user = user;
    }

    /** Creates a user with the role and signs them in. */
    public static StaffBrowser signedIn(TestRestTemplate http, UserRepository users, PasswordEncoder encoder, Role role) {
        var u = new User("t" + UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD), role + " Tester", null, role);
        var b = new StaffBrowser(http, users.save(u));
        var res = b.call(HttpMethod.POST, "/api/auth/login", Map.of("email", u.getEmail(), "password", PASSWORD));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        return b;
    }

    public ResponseEntity<Map> call(HttpMethod method, String url, Object body) {
        return exchange(method, url, body, MediaType.APPLICATION_JSON, Map.class);
    }

    public <T> ResponseEntity<T> exchange(HttpMethod method, String url, Object body, MediaType type, Class<T> responseType) {
        if (xsrf == null) capture(http.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers(MediaType.APPLICATION_JSON)), Map.class));
        var res = http.exchange(url, method, new HttpEntity<>(body, headers(type)), responseType);
        capture(res);
        return res;
    }

    private HttpHeaders headers(MediaType type) {
        var h = new HttpHeaders();
        h.setContentType(type);
        h.add("X-Forwarded-For", ip);
        var cookies = new StringBuilder();
        if (session != null) cookies.append("CARMART_SESSION=").append(session).append("; ");
        if (xsrf != null) {
            cookies.append("XSRF-TOKEN=").append(xsrf);
            h.add("X-XSRF-TOKEN", xsrf);
        }
        if (!cookies.isEmpty()) h.add(HttpHeaders.COOKIE, cookies.toString());
        return h;
    }

    private void capture(ResponseEntity<?> res) {
        List<String> set = res.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of());
        for (String c : set) {
            String kv = c.split(";", 2)[0];
            String name = kv.substring(0, kv.indexOf('=')), value = kv.substring(kv.indexOf('=') + 1);
            if (name.equals("CARMART_SESSION")) session = value.isEmpty() ? null : value;
            if (name.equals("XSRF-TOKEN") && !value.isEmpty()) xsrf = value;
        }
    }
}

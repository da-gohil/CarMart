package com.carmart;

import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;

/** Minimal browser for integration tests: keeps the session + XSRF cookies and echoes the token header like Angular. */
public class TestBrowser {
    private final TestRestTemplate http;
    private String session, xsrf;

    public TestBrowser(TestRestTemplate http) { this.http = http; }

    public static TestBrowser login(TestRestTemplate http, String email, String password) {
        var b = new TestBrowser(http);
        var res = b.call(HttpMethod.POST, "/api/auth/login", Map.of("email", email, "password", password));
        if (!res.getStatusCode().is2xxSuccessful()) throw new IllegalStateException("Login failed: " + res);
        return b;
    }

    @SuppressWarnings("rawtypes")
    public ResponseEntity<Map> call(HttpMethod method, String url, Object body) {
        if (xsrf == null) capture(http.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers(false)), Map.class));
        var res = http.exchange(url, method, new HttpEntity<>(body, headers(true)), Map.class);
        capture(res);
        return res;
    }

    @SuppressWarnings("rawtypes")
    public ResponseEntity<Map> get(String url) { return call(HttpMethod.GET, url, null); }

    @SuppressWarnings("rawtypes")
    public ResponseEntity<Map> post(String url, Object body) { return call(HttpMethod.POST, url, body); }

    private HttpHeaders headers(boolean withToken) {
        var h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        var cookies = new StringBuilder();
        if (session != null) cookies.append("CARMART_SESSION=").append(session).append("; ");
        if (xsrf != null) cookies.append("XSRF-TOKEN=").append(xsrf);
        if (!cookies.isEmpty()) h.add(HttpHeaders.COOKIE, cookies.toString());
        if (withToken && xsrf != null) h.add("X-XSRF-TOKEN", xsrf);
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

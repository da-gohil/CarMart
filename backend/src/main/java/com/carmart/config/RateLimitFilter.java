package com.carmart.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

/** Fixed-window per-IP limits in Redis (INCR + EXPIRE). Fails open: a Redis outage must not take the site down. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    record Rule(String name, String method, Pattern path, int limit, Duration window) {}

    static final List<Rule> RULES = List.of(
            new Rule("login", "POST", Pattern.compile("^/api/auth/login$"), 10, Duration.ofMinutes(1)),
            new Rule("register", "POST", Pattern.compile("^/api/auth/register$"), 5, Duration.ofHours(1)),
            new Rule("inquiry", "POST", Pattern.compile("^/api/listings/\\d+/inquiries$"), 5, Duration.ofMinutes(10)));

    private final StringRedisTemplate redis;

    public RateLimitFilter(StringRedisTemplate redis) { this.redis = redis; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        for (Rule rule : RULES) {
            if (rule.method().equals(req.getMethod()) && rule.path().matcher(req.getRequestURI()).matches()) {
                Long retryAfter = overLimit(rule, req.getRemoteAddr());
                if (retryAfter != null) {
                    res.setStatus(429);
                    res.setHeader("Retry-After", String.valueOf(retryAfter));
                    res.setContentType("application/problem+json");
                    res.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,"
                            + "\"detail\":\"Too many attempts. Please try again in " + retryAfter + " seconds.\"}");
                    return;
                }
                break;
            }
        }
        chain.doFilter(req, res);
    }

    /** @return seconds until the window resets when over the limit, otherwise null. */
    Long overLimit(Rule rule, String ip) {
        String key = "carmart:rl:" + rule.name() + ":" + ip;
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1) redis.expire(key, rule.window());
            if (count != null && count > rule.limit()) {
                Long ttl = redis.getExpire(key);
                if (ttl == null || ttl < 0) { // lost EXPIRE (e.g. crash between calls): repair instead of locking out forever
                    redis.expire(key, rule.window());
                    ttl = rule.window().toSeconds();
                }
                return Math.max(1, ttl);
            }
        } catch (RuntimeException e) {
            log.warn("Rate limiter unavailable, allowing request: {}", e.getMessage());
        }
        return null;
    }
}

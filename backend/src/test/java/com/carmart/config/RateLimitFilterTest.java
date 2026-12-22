package com.carmart.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {
    @SuppressWarnings("unchecked")
    final ValueOperations<String, String> ops = mock(ValueOperations.class);
    final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    final RateLimitFilter filter = new RateLimitFilter(redis);

    RateLimitFilterTest() { when(redis.opsForValue()).thenReturn(ops); }

    MockHttpServletResponse post(String uri) throws Exception {
        var req = new MockHttpServletRequest("POST", uri);
        req.setRemoteAddr("203.0.113.7");
        var res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res;
    }

    @Test
    void firstHitSetsWindowAndPasses() throws Exception {
        when(ops.increment("carmart:rl:login:203.0.113.7")).thenReturn(1L);
        assertThat(post("/api/auth/login").getStatus()).isEqualTo(200);
        verify(redis).expire("carmart:rl:login:203.0.113.7", Duration.ofMinutes(1));
    }

    @Test
    void overLimitReturns429WithRetryAfter() throws Exception {
        when(ops.increment(anyString())).thenReturn(6L);
        when(redis.getExpire(anyString())).thenReturn(420L);
        var res = post("/api/listings/12/inquiries");
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("420");
        assertThat(res.getContentType()).isEqualTo("application/problem+json");
    }

    @Test
    void redisDownFailsOpen() throws Exception {
        when(ops.increment(anyString())).thenThrow(new RedisConnectionFailureException("down"));
        assertThat(post("/api/auth/register").getStatus()).isEqualTo(200);
    }

    @Test
    void unrelatedRoutesAreNotCounted() throws Exception {
        assertThat(post("/api/me/favorites/1").getStatus()).isEqualTo(200);
        verifyNoInteractions(ops);
    }
}

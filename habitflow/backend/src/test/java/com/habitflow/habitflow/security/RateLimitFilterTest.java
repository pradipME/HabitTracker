package com.habitflow.habitflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.config.RateLimitingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure unit tests: no Spring context is started. */
class RateLimitFilterTest {

    private MutableClock clock;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void allowsUpToCapacityThenReturns429WithRetryAfter() throws Exception {
        RateLimitFilter filter = filter(true, 2, 1);

        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.10").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.10").getStatus()).isEqualTo(200);

        MockHttpServletResponse blocked = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request("POST", "/api/v1/auth/login", "203.0.113.10"), blocked, chain);

        assertThat(chain.getRequest()).isNull();
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
        assertThat(blocked.getContentType()).contains("application/json");
        assertThat(blocked.getContentAsString()).contains("Too many requests");
    }

    @Test
    void refillsOneTokenAfterConfiguredInterval() throws Exception {
        RateLimitFilter filter = filter(true, 1, 1);

        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.11").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.11").getStatus()).isEqualTo(429);

        clock.advance(Duration.ofSeconds(61));

        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.11").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.11").getStatus()).isEqualTo(429);
    }

    @Test
    void keysBucketsByIpAndLogicalRoute() throws Exception {
        RateLimitFilter filter = filter(true, 1, 1);

        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.20").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.20").getStatus()).isEqualTo(429);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.21").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/register", "203.0.113.20").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "PUT", "/api/v1/users/me/password", "203.0.113.20").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "PATCH", "/api/v1/users/me/password", "203.0.113.20").getStatus()).isEqualTo(429);
    }

    @Test
    void disabledFilterNeverLimits() throws Exception {
        RateLimitFilter filter = filter(false, 1, 1);

        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.30").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.30").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "POST", "/api/v1/auth/login", "203.0.113.30").getStatus()).isEqualTo(200);
    }

    @Test
    void ignoresOtherRoutes() throws Exception {
        RateLimitFilter filter = filter(true, 1, 1);

        assertThat(consume(filter, "GET", "/api/v1/health", "203.0.113.40").getStatus()).isEqualTo(200);
        assertThat(consume(filter, "GET", "/api/v1/health", "203.0.113.40").getStatus()).isEqualTo(200);
    }

    private RateLimitFilter filter(boolean enabled, int capacity, long refillMinutes) {
        return new RateLimitFilter(
                new RateLimitingProperties(enabled, capacity, refillMinutes, capacity, refillMinutes,
                        capacity, refillMinutes),
                clock,
                new ObjectMapper()
        );
    }

    private MockHttpServletResponse consume(RateLimitFilter filter, String method, String path, String ip)
            throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request(method, path, ip), response, new MockFilterChain());
        return response;
    }

    private MockHttpServletRequest request(String method, String path, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(ip);
        return request;
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}

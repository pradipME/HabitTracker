package com.habitflow.habitflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitflow.habitflow.config.RateLimitingProperties;
import com.habitflow.habitflow.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory token buckets for login, registration and password changes.
 * Requests are keyed by client IP plus logical route; bodies are never read.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REGISTER_PATH = "/api/v1/auth/register";
    private static final String PASSWORD_PATH = "/api/v1/users/me/password";

    private static final String LOGIN_ROUTE = "POST " + LOGIN_PATH;
    private static final String REGISTER_ROUTE = "POST " + REGISTER_PATH;
    /* The real endpoint is PUT; PATCH is included so either method shares one bucket. */
    private static final String PASSWORD_ROUTE = "PASSWORD " + PASSWORD_PATH;

    /** Bounds memory use if a very large number of distinct client addresses is seen. */
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final RateLimitingProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final Map<String, BucketConfig> bucketConfigs;
    private final ConcurrentMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(RateLimitingProperties properties, Clock clock, ObjectMapper objectMapper) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.bucketConfigs = Map.of(
                LOGIN_ROUTE, new BucketConfig(properties.getLoginCapacity(),
                        Duration.ofMinutes(properties.getLoginRefillMinutes())),
                REGISTER_ROUTE, new BucketConfig(properties.getRegisterCapacity(),
                        Duration.ofMinutes(properties.getRegisterRefillMinutes())),
                PASSWORD_ROUTE, new BucketConfig(properties.getPasswordCapacity(),
                        Duration.ofMinutes(properties.getPasswordRefillMinutes()))
        );
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.isEnabled() || routeKey(request) == null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String route = routeKey(request);
        BucketConfig config = route == null ? null : bucketConfigs.get(route);
        if (config == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        Instant now = clock.instant();
        TokenBucket bucket = bucketFor(route + "|" + clientIp, config, now);
        long retryAfterSeconds = bucket.retryAfterSeconds(now);
        if (retryAfterSeconds > 0) {
            LOG.debug("Rate limit hit for {} from {}", route, clientIp);
            reject(request, response, retryAfterSeconds);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private TokenBucket bucketFor(String key, BucketConfig config, Instant now) {
        TokenBucket existing = buckets.get(key);
        if (existing != null) {
            return existing;
        }
        if (buckets.size() >= MAX_TRACKED_KEYS) {
            buckets.entrySet().removeIf(entry -> entry.getValue().isIdle(now));
            if (buckets.size() >= MAX_TRACKED_KEYS) {
                buckets.clear();
            }
        }
        TokenBucket created = new TokenBucket(config.capacity(), config.refillInterval(), now);
        TokenBucket raced = buckets.putIfAbsent(key, created);
        return raced == null ? created : raced;
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, long retryAfterSeconds)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), ApiError.of(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "Too many requests",
                "Please retry later.",
                request.getRequestURI()
        ));
    }

    private String routeKey(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        String method = request.getMethod();
        if (HttpMethod.POST.name().equalsIgnoreCase(method)) {
            if (LOGIN_PATH.equals(path)) {
                return LOGIN_ROUTE;
            }
            if (REGISTER_PATH.equals(path)) {
                return REGISTER_ROUTE;
            }
        }
        if ((HttpMethod.PUT.name().equalsIgnoreCase(method) || HttpMethod.PATCH.name().equalsIgnoreCase(method))
                && PASSWORD_PATH.equals(path)) {
            return PASSWORD_ROUTE;
        }
        return null;
    }

    private record BucketConfig(int capacity, Duration refillInterval) {
    }

    /** One bucket per IP and route. Refill is continuous so Retry-After can be estimated. */
    static final class TokenBucket {

        private final int capacity;
        private final Duration refillInterval;
        private double tokens;
        private Instant lastRefill;

        TokenBucket(int capacity, Duration refillInterval, Instant now) {
            this.capacity = capacity;
            this.refillInterval = refillInterval;
            this.tokens = capacity;
            this.lastRefill = now;
        }

        synchronized long retryAfterSeconds(Instant now) {
            if (!now.isBefore(lastRefill)) {
                double added = (double) Duration.between(lastRefill, now).toNanos()
                        / refillInterval.toNanos();
                if (added > 0) {
                    tokens = Math.min(capacity, tokens + added);
                    lastRefill = now;
                }
            }
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return 0;
            }
            double deficit = 1.0 - tokens;
            return Math.max(1L, (long) Math.ceil(deficit * refillInterval.toSeconds()));
        }

        synchronized boolean isIdle(Instant now) {
            return !lastRefill.isAfter(now.minus(refillInterval));
        }

        Duration refillInterval() {
            return refillInterval;
        }
    }
}

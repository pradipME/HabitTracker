package com.habitflow.habitflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Feature switch and token-bucket settings for brute-force-sensitive endpoints.
 * Tests disable the filter with {@code app.security.rate-limiting.enabled=false}.
 */
@Component
@ConfigurationProperties(prefix = "app.security.rate-limiting")
public class RateLimitingProperties {

    private boolean enabled = true;
    private int loginCapacity = 10;
    private long loginRefillMinutes = 15;
    private int registerCapacity = 5;
    private long registerRefillMinutes = 60;
    private int passwordCapacity = 10;
    private long passwordRefillMinutes = 15;

    public RateLimitingProperties() {
    }

    public RateLimitingProperties(boolean enabled, int loginCapacity, long loginRefillMinutes,
                                  int registerCapacity, long registerRefillMinutes,
                                  int passwordCapacity, long passwordRefillMinutes) {
        setEnabled(enabled);
        setLoginCapacity(loginCapacity);
        setLoginRefillMinutes(loginRefillMinutes);
        setRegisterCapacity(registerCapacity);
        setRegisterRefillMinutes(registerRefillMinutes);
        setPasswordCapacity(passwordCapacity);
        setPasswordRefillMinutes(passwordRefillMinutes);
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Alias used by the filter. */
    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getLoginCapacity() {
        return loginCapacity;
    }

    public int loginCapacity() {
        return loginCapacity;
    }

    public void setLoginCapacity(int loginCapacity) {
        requirePositive(loginCapacity, "login-capacity");
        this.loginCapacity = loginCapacity;
    }

    public long getLoginRefillMinutes() {
        return loginRefillMinutes;
    }

    public long loginRefillMinutes() {
        return loginRefillMinutes;
    }

    public void setLoginRefillMinutes(long loginRefillMinutes) {
        requirePositive(loginRefillMinutes, "login-refill-minutes");
        this.loginRefillMinutes = loginRefillMinutes;
    }

    public int getRegisterCapacity() {
        return registerCapacity;
    }

    public int registerCapacity() {
        return registerCapacity;
    }

    public void setRegisterCapacity(int registerCapacity) {
        requirePositive(registerCapacity, "register-capacity");
        this.registerCapacity = registerCapacity;
    }

    public long getRegisterRefillMinutes() {
        return registerRefillMinutes;
    }

    public long registerRefillMinutes() {
        return registerRefillMinutes;
    }

    public void setRegisterRefillMinutes(long registerRefillMinutes) {
        requirePositive(registerRefillMinutes, "register-refill-minutes");
        this.registerRefillMinutes = registerRefillMinutes;
    }

    public int getPasswordCapacity() {
        return passwordCapacity;
    }

    public int passwordCapacity() {
        return passwordCapacity;
    }

    public void setPasswordCapacity(int passwordCapacity) {
        requirePositive(passwordCapacity, "password-capacity");
        this.passwordCapacity = passwordCapacity;
    }

    public long getPasswordRefillMinutes() {
        return passwordRefillMinutes;
    }

    public long passwordRefillMinutes() {
        return passwordRefillMinutes;
    }

    public void setPasswordRefillMinutes(long passwordRefillMinutes) {
        requirePositive(passwordRefillMinutes, "password-refill-minutes");
        this.passwordRefillMinutes = passwordRefillMinutes;
    }

    private static void requirePositive(long value, String name) {
        if (value <= 0) {
            throw new IllegalStateException("app.security.rate-limiting." + name + " must be greater than zero.");
        }
    }
}

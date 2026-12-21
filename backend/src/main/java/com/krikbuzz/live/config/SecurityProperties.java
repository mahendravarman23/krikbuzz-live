package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security configuration properties (e.g. BCrypt work factor).
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        int bcryptStrength
) {
    public int effectiveBcryptStrength() {
        return bcryptStrength >= 4 && bcryptStrength <= 31 ? bcryptStrength : 12;
    }
}

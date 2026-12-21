package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional environment-based admin provisioning properties.
 */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(
        String email,
        String password,
        String name
) {
}

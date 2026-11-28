package com.rumi.buildingmanagement.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Objects;

/**
 * {@code rumi.invitations.*}: how long an invitation lasts, and the frontend page that opens it. The token goes
 * in the fragment ({@code <base-url>#token=...}), so browsers do not send it to any server or log.
 */
@ConfigurationProperties(prefix = "rumi.invitations")
public record InvitationProperties(Duration ttl, String baseUrl) {

    public InvitationProperties {
        ttl = Objects.requireNonNullElse(ttl, Duration.ofDays(7));
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalStateException("rumi.invitations.ttl must be a positive duration");
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("rumi.invitations.base-url is not set");
        }
    }

    public String invitationUrl(String token) {
        return baseUrl + "#token=" + token;
    }
}

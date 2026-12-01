package com.rumi.buildingmanagement.application;

import java.time.Duration;
import java.util.Objects;

/**
 * How long an invitation can be accepted after it is created (7 days by default).
 */
public record InvitationPolicy(Duration timeToLive) {

    public InvitationPolicy {
        Objects.requireNonNull(timeToLive, "Invitation time to live is required");
        if (timeToLive.isNegative() || timeToLive.isZero()) {
            throw new IllegalArgumentException("Invitation time to live must be positive");
        }
    }
}

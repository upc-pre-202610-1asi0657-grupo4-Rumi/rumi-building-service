package com.rumi.buildingmanagement.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Local copy of the current subscription of a building in Billing (T10b), fed by SubscriptionChanged, so the
 * platform can list buildings with their plan without calling Billing. Billing does not store an active subscription
 * as expired when it reaches its end, so "active" is computed with {@link #isActiveAt(Instant)}.
 *
 * @param startsAt  null while it waits for its first payment
 * @param expiresAt null while it waits for its first payment
 * @param updatedAt when the event that wrote it occurred; an older event never overwrites a newer one
 */
public record BuildingSubscription(UUID buildingId, UUID subscriptionId, String planCode, String status,
                                   Instant startsAt, Instant expiresAt, Instant updatedAt) {

    public BuildingSubscription {
        Objects.requireNonNull(buildingId, "buildingId is required");
        Objects.requireNonNull(subscriptionId, "subscriptionId is required");
        Objects.requireNonNull(planCode, "planCode is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(updatedAt, "updatedAt is required");
    }

    public boolean isActiveAt(Instant now) {
        return "ACTIVE".equals(status) && expiresAt != null && now.isBefore(expiresAt);
    }
}

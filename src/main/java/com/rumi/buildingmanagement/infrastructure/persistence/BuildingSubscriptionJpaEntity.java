package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.BuildingSubscription;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "building_subscriptions")
public class BuildingSubscriptionJpaEntity {

    @Id
    @Column(name = "building_id")
    private UUID buildingId;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "plan_code", nullable = false, length = 20)
    private String planCode;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BuildingSubscriptionJpaEntity() {
    }

    BuildingSubscriptionJpaEntity(BuildingSubscription subscription) {
        this.buildingId = subscription.buildingId();
        this.subscriptionId = subscription.subscriptionId();
        this.planCode = subscription.planCode();
        this.status = subscription.status();
        this.startsAt = subscription.startsAt();
        this.expiresAt = subscription.expiresAt();
        this.updatedAt = subscription.updatedAt();
    }

    BuildingSubscription toDomain() {
        return new BuildingSubscription(buildingId, subscriptionId, planCode, status, startsAt, expiresAt, updatedAt);
    }
}

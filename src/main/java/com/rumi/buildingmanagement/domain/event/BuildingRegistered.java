package com.rumi.buildingmanagement.domain.event;

import com.rumi.buildingmanagement.domain.model.Building;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An administrator registered a building. IAM links the administrator to the building, so that the next token of
 * the administrator carries it in buildingIds; Billing keeps its name for the platform (T10b, additive field).
 * {@code eventId} lets consumers discard a redelivered event.
 */
public record BuildingRegistered(UUID eventId, UUID buildingId, UUID administratorId, String name,
                                 Instant occurredAt) {

    public static final String EVENT_TYPE = "BuildingRegistered";

    public BuildingRegistered {
        Objects.requireNonNull(eventId, "Event id is required");
        Objects.requireNonNull(buildingId, "Building id is required");
        Objects.requireNonNull(administratorId, "Administrator id is required");
        Objects.requireNonNull(name, "Building name is required");
        Objects.requireNonNull(occurredAt, "Occurrence time is required");
    }

    public static BuildingRegistered of(Building building, UUID eventId, Instant occurredAt) {
        return new BuildingRegistered(eventId, building.getId(), building.getAdministratorUserId(),
                building.getProfile().name(), occurredAt);
    }
}

package com.rumi.buildingmanagement.domain.event;

import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.OccupancyType;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A resident accepted an invitation and joined the building. IAM links the resident to the building, so that its
 * next token carries it in buildingIds. {@code eventId} lets consumers discard a redelivered event.
 */
public record ResidentJoinedBuilding(UUID eventId, UUID buildingId, UUID residentId, UUID invitationId,
                                     OccupancyType occupancy, Instant occurredAt) {

    public static final String EVENT_TYPE = "ResidentJoinedBuilding";

    public ResidentJoinedBuilding {
        Objects.requireNonNull(eventId, "Event id is required");
        Objects.requireNonNull(buildingId, "Building id is required");
        Objects.requireNonNull(residentId, "Resident id is required");
        Objects.requireNonNull(invitationId, "Invitation id is required");
        Objects.requireNonNull(occupancy, "Occupancy type is required");
        Objects.requireNonNull(occurredAt, "Occurrence time is required");
    }

    public static ResidentJoinedBuilding of(BuildingResident resident, UUID eventId) {
        return new ResidentJoinedBuilding(eventId, resident.buildingId(), resident.userId(), resident.invitationId(),
                resident.occupancy(), resident.joinedAt());
    }
}

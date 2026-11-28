package com.rumi.buildingmanagement.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A resident of the building: a RESIDENT user who accepted an invitation of its administrator.
 */
public record BuildingResident(UUID buildingId, UUID userId, OccupancyType occupancy, UUID invitationId,
                               Instant joinedAt) {

    public BuildingResident {
        Objects.requireNonNull(buildingId, "Building id is required");
        Objects.requireNonNull(userId, "Resident user id is required");
        Objects.requireNonNull(occupancy, "Occupancy type is required");
        Objects.requireNonNull(invitationId, "Invitation id is required");
        Objects.requireNonNull(joinedAt, "Joining time is required");
    }

    public static BuildingResident joinedWith(ResidentInvitation invitation) {
        return new BuildingResident(invitation.getBuildingId(), invitation.getUsedBy(), invitation.getOccupancy(),
                invitation.getId(), invitation.getUsedAt());
    }
}

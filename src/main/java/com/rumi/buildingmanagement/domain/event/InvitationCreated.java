package com.rumi.buildingmanagement.domain.event;

import com.rumi.buildingmanagement.domain.model.ResidentInvitation;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An administrator created an invitation for a resident (T10b). IAM writes it in the audit timeline of the
 * administrator. Neither the token nor its hash travel: only ids and dates.
 */
public record InvitationCreated(UUID eventId, UUID invitationId, UUID buildingId, UUID invitedBy, String occupancy,
                                Instant expiresAt, Instant occurredAt) {

    public static final String EVENT_TYPE = "InvitationCreated";

    public InvitationCreated {
        Objects.requireNonNull(eventId, "Event id is required");
        Objects.requireNonNull(invitationId, "Invitation id is required");
        Objects.requireNonNull(buildingId, "Building id is required");
        Objects.requireNonNull(invitedBy, "Inviting administrator is required");
        Objects.requireNonNull(occurredAt, "Occurrence time is required");
    }

    public static InvitationCreated of(ResidentInvitation invitation, UUID eventId) {
        return new InvitationCreated(eventId, invitation.getId(), invitation.getBuildingId(),
                invitation.getInvitedBy(), invitation.getOccupancy().name(), invitation.getExpiresAt(),
                invitation.getCreatedAt());
    }
}

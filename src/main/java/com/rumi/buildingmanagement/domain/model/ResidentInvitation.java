package com.rumi.buildingmanagement.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An invitation of the building's administrator for a resident to join the building (US06). Only the SHA-256 of
 * its single-use token is kept; the token itself is shown once, when the invitation is created. It expires at
 * {@code expiresAt}.
 */
public final class ResidentInvitation {

    public static final int TOKEN_HASH_LENGTH = 64;

    private final UUID id;
    private final UUID buildingId;
    private final OccupancyType occupancy;
    private final String tokenHash;
    private final UUID invitedBy;
    private InvitationStatus status;
    private final Instant createdAt;
    private final Instant expiresAt;
    private Instant usedAt;
    private UUID usedBy;

    public ResidentInvitation(UUID id, UUID buildingId, OccupancyType occupancy, String tokenHash, UUID invitedBy,
                              InvitationStatus status, Instant createdAt, Instant expiresAt, Instant usedAt,
                              UUID usedBy) {
        this.id = Objects.requireNonNull(id, "Invitation id is required");
        this.buildingId = Objects.requireNonNull(buildingId, "Invitation building id is required");
        this.occupancy = Objects.requireNonNull(occupancy, "Occupancy type is required");
        this.tokenHash = requireTokenHash(tokenHash);
        this.invitedBy = Objects.requireNonNull(invitedBy, "Inviting administrator is required");
        this.status = Objects.requireNonNull(status, "Invitation status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Invitation creation time is required");
        this.expiresAt = Objects.requireNonNull(expiresAt, "Invitation expiration time is required");
        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("An invitation must expire after it is created");
        }
        this.usedAt = usedAt;
        this.usedBy = usedBy;
    }

    /**
     * Creates a pending invitation that expires {@code timeToLive} after {@code createdAt}.
     */
    public static ResidentInvitation issue(UUID id, UUID buildingId, OccupancyType occupancy, String tokenHash,
                                           UUID invitedBy, Instant createdAt, Duration timeToLive) {
        return new ResidentInvitation(id, buildingId, occupancy, tokenHash, invitedBy, InvitationStatus.PENDING,
                createdAt, createdAt.plus(timeToLive), null, null);
    }

    /**
     * The resident accepts the invitation. Accepting again by the same resident changes nothing.
     *
     * @return true if the invitation was accepted now, false if this resident had already accepted it
     * @throws InvitationAlreadyUsedException if another user used it
     * @throws InvitationExpiredException     if its time is over
     */
    public boolean accept(UUID residentId, Instant now) {
        Objects.requireNonNull(residentId, "Resident id is required");
        if (status == InvitationStatus.USED) {
            if (residentId.equals(usedBy)) {
                return false;
            }
            throw new InvitationAlreadyUsedException();
        }
        if (statusAt(now) == InvitationStatus.EXPIRED) {
            throw new InvitationExpiredException();
        }
        this.status = InvitationStatus.USED;
        this.usedAt = now;
        this.usedBy = residentId;
        return true;
    }

    public boolean wasAcceptedBy(UUID userId) {
        return status == InvitationStatus.USED && userId.equals(usedBy);
    }

    /**
     * The status at {@code now}: a pending invitation whose time is over reads as EXPIRED.
     */
    public InvitationStatus statusAt(Instant now) {
        if (status == InvitationStatus.PENDING && !now.isBefore(expiresAt)) {
            return InvitationStatus.EXPIRED;
        }
        return status;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBuildingId() {
        return buildingId;
    }

    public OccupancyType getOccupancy() {
        return occupancy;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getInvitedBy() {
        return invitedBy;
    }

    /** The stored status; use {@link #statusAt(Instant)} to take the expiration into account. */
    public InvitationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public UUID getUsedBy() {
        return usedBy;
    }

    /** Never prints the token hash. */
    @Override
    public String toString() {
        return "ResidentInvitation[id=" + id + ", buildingId=" + buildingId + ", status=" + status + "]";
    }

    private static String requireTokenHash(String tokenHash) {
        if (tokenHash == null || tokenHash.length() != TOKEN_HASH_LENGTH) {
            throw new IllegalArgumentException("Invitation token hash must have " + TOKEN_HASH_LENGTH + " characters");
        }
        return tokenHash;
    }
}

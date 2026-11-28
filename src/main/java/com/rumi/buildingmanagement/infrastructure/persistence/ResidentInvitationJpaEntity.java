package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.InvitationStatus;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resident_invitations")
public class ResidentInvitationJpaEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private BuildingJpaEntity building;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OccupancyType occupancy;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "invited_by", nullable = false)
    private UUID invitedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvitationStatus status;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "used_by")
    private UUID usedBy;

    protected ResidentInvitationJpaEntity() {
    }

    public ResidentInvitationJpaEntity(UUID id, BuildingJpaEntity building, OccupancyType occupancy, String tokenHash,
                                       UUID invitedBy, InvitationStatus status, Instant createdAt, Instant expiresAt,
                                       Instant usedAt, UUID usedBy) {
        this.id = id;
        this.building = building;
        this.occupancy = occupancy;
        this.tokenHash = tokenHash;
        this.invitedBy = invitedBy;
        this.status = status;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.usedBy = usedBy;
    }

    public UUID getId() {
        return id;
    }

    public BuildingJpaEntity getBuilding() {
        return building;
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
}

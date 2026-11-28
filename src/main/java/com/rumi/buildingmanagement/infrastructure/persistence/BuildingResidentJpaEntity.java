package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.OccupancyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Always new ({@link Persistable}): a second membership of the same user in the same building fails on the key.
 */
@Entity
@Table(name = "building_residents")
@IdClass(BuildingResidentJpaEntity.Key.class)
public class BuildingResidentJpaEntity implements Persistable<BuildingResidentJpaEntity.Key> {

    @Id
    @Column(name = "building_id")
    private UUID buildingId;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OccupancyType occupancy;

    @Column(name = "invitation_id", nullable = false)
    private UUID invitationId;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    protected BuildingResidentJpaEntity() {
    }

    public BuildingResidentJpaEntity(UUID buildingId, UUID userId, OccupancyType occupancy, UUID invitationId,
                                     Instant joinedAt) {
        this.buildingId = buildingId;
        this.userId = userId;
        this.occupancy = occupancy;
        this.invitationId = invitationId;
        this.joinedAt = joinedAt;
    }

    @Override
    public Key getId() {
        return new Key(buildingId, userId);
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }

    public UUID getBuildingId() {
        return buildingId;
    }

    public UUID getUserId() {
        return userId;
    }

    public OccupancyType getOccupancy() {
        return occupancy;
    }

    public UUID getInvitationId() {
        return invitationId;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public static class Key implements Serializable {

        private UUID buildingId;
        private UUID userId;

        protected Key() {
        }

        public Key(UUID buildingId, UUID userId) {
            this.buildingId = buildingId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(buildingId, key.buildingId)
                    && Objects.equals(userId, key.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(buildingId, userId);
        }
    }
}

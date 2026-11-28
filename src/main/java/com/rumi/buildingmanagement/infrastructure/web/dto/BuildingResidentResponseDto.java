package com.rumi.buildingmanagement.infrastructure.web.dto;

import com.rumi.buildingmanagement.domain.model.OccupancyType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "BuildingResidentResponse", description = "The building the resident joined")
public record BuildingResidentResponseDto(
        @Schema(description = "Identifier of the building", example = "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d")
        UUID buildingId,
        @Schema(description = "OWNER (propietario) or TENANT (inquilino)", example = "OWNER")
        OccupancyType occupancy,
        @Schema(description = "Moment the resident accepted the invitation (UTC)", example = "2026-11-29T10:00:00Z")
        Instant joinedAt
) {
}

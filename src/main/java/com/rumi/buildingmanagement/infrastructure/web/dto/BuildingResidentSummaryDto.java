package com.rumi.buildingmanagement.infrastructure.web.dto;

import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "BuildingResidentSummary", description = "A resident membership in a building")
public record BuildingResidentSummaryDto(
        UUID userId,
        OccupancyType occupancy,
        Instant joinedAt
) {

    public static BuildingResidentSummaryDto from(BuildingResident resident) {
        return new BuildingResidentSummaryDto(resident.userId(), resident.occupancy(), resident.joinedAt());
    }
}

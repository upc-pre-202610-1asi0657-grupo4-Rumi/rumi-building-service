package com.rumi.buildingmanagement.infrastructure.web.dto;

import com.rumi.buildingmanagement.domain.model.OccupancyType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(name = "InvitationRequest", description = "Building the resident is invited to and how the resident lives in it")
public record InvitationRequestDto(
        @Schema(description = "Identifier of the building; the signed-in user must be its administrator",
                example = "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        UUID buildingId,
        @Schema(description = "OWNER (propietario) or TENANT (inquilino)", example = "OWNER",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        OccupancyType occupancy
) {
}

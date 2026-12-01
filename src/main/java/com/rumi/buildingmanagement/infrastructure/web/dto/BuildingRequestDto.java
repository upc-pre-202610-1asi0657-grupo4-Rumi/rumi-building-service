package com.rumi.buildingmanagement.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "BuildingRequest", description = "Data required to register a building")
public record BuildingRequestDto(
        @Schema(description = "Name of the building", example = "Torre Miraflores", maxLength = 100,
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 100)
        String name,
        @Schema(description = "Street address of the building", example = "Av. Larco 1234, Miraflores",
                maxLength = 200, requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank
        @Size(max = 200)
        String address,
        @Schema(description = "Number of floors", example = "12", minimum = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(1)
        Integer floors,
        @Schema(description = "Year the building was built", example = "2015", minimum = "1800", maximum = "2100",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(1800)
        @Max(2100)
        Integer constructionYear,
        @Schema(description = "Number of housing units", example = "48", minimum = "1",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull
        @Min(1)
        Integer units
) {
}
